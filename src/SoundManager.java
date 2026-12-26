import javax.sound.sampled.*;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

class SoundManager {
    static final float BGM_NORMAL_DB = 2.0f;
    private static final float BGM_DUCKED_DB = -18.0f;
    private static final float SFX_DEFAULT_DB = -11.0f;
    private static final float SFX_SHOOT_DB = -14.5f;
    private static final long SHOOT_SFX_COOLDOWN_MS = 90L;

    private Clip currentClip;
    private String currentTrackKey = "";
    private Clip qteBgmClip;   // 果實 QTE 挑戰疊加混音音樂
    private Clip superBgmClip; // 超狀態疊加混音音樂
    private final ConcurrentHashMap<String, Long> lastSfxPlayMs = new ConcurrentHashMap<>();

    public synchronized void playBgm(String key, String... candidatePaths) {
        if (key != null && key.equals(currentTrackKey) && currentClip != null && currentClip.isRunning()) {
            return;
        }
        stopBgm();
        currentTrackKey = key;

        File audioFile = resolveAudioFile(candidatePaths);
        if (audioFile == null) {
            System.out.println("[BGM] 找不到音樂檔案 (" + key + ")，請確認放於 " + AssetPaths.MUSIC_DIR + "/ 且為 .wav");
            return;
        }

        try {
            Clip clip = openClip(audioFile);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            clip.start();
            currentClip = clip;
            setClipGain(currentClip, BGM_NORMAL_DB);
            System.out.println("[BGM] 播放中 (" + key + "): " + audioFile.getPath());
        } catch (Exception e) {
            currentClip = null;
            System.out.println("[BGM] 播放失敗 (" + key + ") [" + audioFile.getName() + "]: " + e.getMessage());
        }
    }

    public synchronized void stopBgm() {
        if (currentClip != null) {
            try {
                currentClip.stop();
                currentClip.close();
            } catch (Exception ignored) {}
            currentClip = null;
        }
        currentTrackKey = "";
    }

    // 動態調整主背景音樂音量（單位 dB，例如 -18.0f 為很小聲，BGM_NORMAL_DB 為正常關卡音量）
    public synchronized void setBgmVolumeDb(float db) {
        if (currentClip != null) {
            setClipGain(currentClip, db);
        }
    }

    // 開始果實 QTE 混音（壓低關卡 BGM + 疊加 qte BGM）
    public synchronized void startQteBgm(String... candidatePaths) {
        stopSuperBgm();
        setBgmVolumeDb(BGM_DUCKED_DB);
        if (qteBgmClip != null && qteBgmClip.isRunning()) {
            return;
        }

        File audioFile = resolveAudioFile(candidatePaths);
        if (audioFile == null) {
            System.out.println("[QTE BGM] 找不到果實 QTE 音樂檔案");
            return;
        }

        try {
            qteBgmClip = openClip(audioFile);
            setClipGain(qteBgmClip, BGM_NORMAL_DB);
            qteBgmClip.loop(Clip.LOOP_CONTINUOUSLY);
            qteBgmClip.start();
            System.out.println("[QTE BGM] 混音播放中: " + audioFile.getPath());
        } catch (Exception e) {
            qteBgmClip = null;
            System.out.println("[QTE BGM] 播放失敗: " + e.getMessage());
        }
    }

    // 結束果實 QTE 混音（若未進入超狀態，恢復關卡 BGM 音量）
    public synchronized void stopQteBgm(boolean restoreStageVolume) {
        if (qteBgmClip != null) {
            try {
                qteBgmClip.stop();
                qteBgmClip.close();
            } catch (Exception ignored) {}
            qteBgmClip = null;
        }
        if (restoreStageVolume && (superBgmClip == null || !superBgmClip.isRunning())) {
            setBgmVolumeDb(BGM_NORMAL_DB);
        }
    }

    // 開始玩家超狀態混音（壓低關卡 BGM + 疊加 super BGM）
    public synchronized void startSuperBgm(String... candidatePaths) {
        stopQteBgm(false);
        setBgmVolumeDb(BGM_DUCKED_DB);
        if (superBgmClip != null && superBgmClip.isRunning()) {
            return;
        }

        File audioFile = resolveAudioFile(candidatePaths);
        if (audioFile == null) {
            System.out.println("[SUPER BGM] 找不到超狀態音樂檔案");
            return;
        }

        try {
            superBgmClip = openClip(audioFile);
            setClipGain(superBgmClip, BGM_NORMAL_DB);
            superBgmClip.loop(Clip.LOOP_CONTINUOUSLY);
            superBgmClip.start();
            System.out.println("[SUPER BGM] 混音播放中: " + audioFile.getPath());
        } catch (Exception e) {
            superBgmClip = null;
            System.out.println("[SUPER BGM] 播放失敗: " + e.getMessage());
        }
    }

    // 結束玩家超狀態混音（停止超狀態音樂 + 恢復關卡 BGM 音量）
    public synchronized void stopSuperBgm() {
        if (superBgmClip != null) {
            try {
                superBgmClip.stop();
                superBgmClip.close();
            } catch (Exception ignored) {}
            superBgmClip = null;
        }
        if (qteBgmClip == null || !qteBgmClip.isRunning()) {
            setBgmVolumeDb(BGM_NORMAL_DB);
        }
    }

    // 播放一次性短音效（可同時重疊播放，並對高頻射擊音效做節流避免蓋掉 BGM）
    public void playSfx(String fileName) {
        File f = new File(AssetPaths.MUSIC_DIR + File.separator + fileName);
        if (!f.exists() || !f.isFile()) return;

        boolean isShoot = fileName.contains("shoot");
        long now = System.currentTimeMillis();
        if (isShoot) {
            Long last = lastSfxPlayMs.get(fileName);
            if (last != null && now - last < SHOOT_SFX_COOLDOWN_MS) {
                return;
            }
            lastSfxPlayMs.put(fileName, now);
        }

        float gainDb = isShoot ? SFX_SHOOT_DB : SFX_DEFAULT_DB;

        new Thread(() -> {
            try {
                Clip clip = openClip(f);
                setClipGain(clip, gainDb);
                clip.addLineListener(ev -> {
                    if (ev.getType() == LineEvent.Type.STOP) {
                        clip.close();
                    }
                });
                clip.start();
            } catch (Exception e) {
                System.out.println("[SFX] 播放失敗 [" + fileName + "]: " + e.getMessage());
            }
        }).start();
    }

    // 依候選檔名順序尋找第一個存在的音效檔並播放
    public void playSfxCandidates(String... fileNames) {
        for (String name : fileNames) {
            if (name == null || name.isEmpty()) continue;
            File f = new File(AssetPaths.MUSIC_DIR + File.separator + name);
            if (f.exists() && f.isFile()) {
                System.out.println("[SFX] 命中: " + name);
                playSfx(name);
                return;
            }
        }
        System.out.println("[SFX] 找不到候選音檔");
    }

    @SuppressWarnings("resource")
    private Clip openClip(File audioFile) throws Exception {
        AudioInputStream rawStream = AudioSystem.getAudioInputStream(audioFile);
        AudioInputStream playableStream = rawStream;
        try {
            AudioFormat base = rawStream.getFormat();
            boolean needsConvert =
                    base.getEncoding() != AudioFormat.Encoding.PCM_SIGNED ||
                    base.getSampleSizeInBits() != 16 ||
                    base.isBigEndian() ||
                    base.getSampleRate() > 48000f ||
                    base.getSampleRate() <= 0f;

            if (needsConvert) {
                float targetRate = (base.getSampleRate() > 0f && base.getSampleRate() <= 48000f)
                        ? base.getSampleRate()
                        : 44100f;
                int channels = Math.max(1, Math.min(2, base.getChannels()));
                AudioFormat targetFormat = new AudioFormat(
                        AudioFormat.Encoding.PCM_SIGNED,
                        targetRate,
                        16,
                        channels,
                        channels * 2,
                        targetRate,
                        false
                );
                if (AudioSystem.isConversionSupported(targetFormat, base)) {
                    playableStream = AudioSystem.getAudioInputStream(targetFormat, rawStream);
                }
            }

            Clip clip = AudioSystem.getClip();
            clip.open(playableStream);
            return clip;
        } catch (Exception e) {
            if (playableStream != rawStream) {
                try { playableStream.close(); } catch (Exception ignored) {}
            }
            try { rawStream.close(); } catch (Exception ignored) {}
            throw e;
        }
    }

    private void setClipGain(Clip clip, float targetDb) {
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float clamped = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), targetDb));
            gain.setValue(clamped);
        }
    }

    private File resolveAudioFile(String... candidatePaths) {
        for (String path : candidatePaths) {
            File f = new File(path);
            if (f.exists() && f.isFile()) return f;
        }
        return null;
    }
}
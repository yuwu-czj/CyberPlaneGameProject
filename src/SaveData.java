import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

class SaveData {
    private static final String SAVE_DIR = AssetPaths.SAVE_DIR;
    private static final String LAST_PLAYER_FILE = SAVE_DIR + File.separator + "last_player.properties";

    String playerName = "";
    int unlockedStage = 1; // 1~4
    int[] bestScore = new int[5]; // index 1~4
    long[] bestTimeSec = new long[5]; // index 1~4
    boolean[] enhanceUsed = new boolean[5]; // 每關只能進一次增強遊戲
    int bonusDamage = 0; // 永久增強攻擊力
    int bonusMaxHp = 0;  // 永久增強血量上限

    public SaveData() {
        resetDefaults();
    }

    public void resetDefaults() {
        unlockedStage = 1;
        Arrays.fill(bestScore, 0);
        Arrays.fill(bestTimeSec, 9999);
        Arrays.fill(enhanceUsed, false);
        bonusDamage = 0;
        bonusMaxHp = 0;
    }

    private File ensureSaveDir() {
        File dir = new File(SAVE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private String toSafeFileKey(String name) {
        String trimmed = (name == null || name.trim().isEmpty()) ? "Player1" : name.trim();
        String cleaned = trimmed.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (!cleaned.equals(trimmed)) {
            cleaned = cleaned + "_" + Integer.toHexString(trimmed.hashCode());
        }
        return cleaned;
    }

    private File getPlayerSaveFile(String name) {
        File dir = ensureSaveDir();
        return new File(dir, "save_" + toSafeFileKey(name) + ".properties");
    }

    public String getLastPlayerName() {
        File f = new File(LAST_PLAYER_FILE);
        if (!f.exists()) return "";
        Properties props = new Properties();
        try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            props.load(reader);
            return props.getProperty("lastPlayer", "");
        } catch (Exception e) {
            return "";
        }
    }

    private void saveLastPlayerName(String name) {
        ensureSaveDir();
        Properties props = new Properties();
        props.setProperty("lastPlayer", name);
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(LAST_PLAYER_FILE), StandardCharsets.UTF_8)) {
            props.store(writer, "Last Logged-in Player");
        } catch (Exception e) {
            System.out.println("儲存上次登入玩家失敗：" + e.getMessage());
        }
    }

    public List<String> listSavedPlayers() {
        List<String> names = new ArrayList<>();
        File dir = new File(SAVE_DIR);
        if (!dir.exists() || !dir.isDirectory()) return names;
        File[] files = dir.listFiles((d, fname) -> fname.startsWith("save_") && fname.endsWith(".properties"));
        if (files == null) return names;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            Properties props = new Properties();
            try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                props.load(reader);
                String pName = props.getProperty("playerName", "").trim();
                if (!pName.isEmpty()) names.add(pName);
            } catch (Exception ignored) {}
        }
        return names;
    }

    public void loadForPlayer(String name) {
        String cleanName = (name == null || name.trim().isEmpty()) ? "Player1" : name.trim();
        this.playerName = cleanName;
        resetDefaults();

        File f = getPlayerSaveFile(cleanName);
        if (f.exists()) {
            Properties props = new Properties();
            try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                props.load(reader);
                playerName = props.getProperty("playerName", cleanName);
                unlockedStage = Integer.parseInt(props.getProperty("unlockedStage", "1"));
                bonusDamage = Integer.parseInt(props.getProperty("bonusDamage", "0"));
                bonusMaxHp = Integer.parseInt(props.getProperty("bonusMaxHp", "0"));
                for (int i = 1; i <= 4; i++) {
                    bestScore[i] = Integer.parseInt(props.getProperty("score_" + i, "0"));
                    bestTimeSec[i] = Long.parseLong(props.getProperty("time_" + i, "9999"));
                    enhanceUsed[i] = Boolean.parseBoolean(props.getProperty("enhanceUsed_" + i, "false"));
                }
            } catch (Exception e) {
                System.out.println("讀取存檔失敗：" + e.getMessage());
            }
        }
        save();
    }

    public void save() {
        if (playerName == null || playerName.trim().isEmpty()) {
            playerName = "Player1";
        }
        File f = getPlayerSaveFile(playerName);
        Properties props = new Properties();
        props.setProperty("playerName", playerName);
        props.setProperty("unlockedStage", String.valueOf(unlockedStage));
        props.setProperty("bonusDamage", String.valueOf(bonusDamage));
        props.setProperty("bonusMaxHp", String.valueOf(bonusMaxHp));
        for (int i = 1; i <= 4; i++) {
            props.setProperty("score_" + i, String.valueOf(bestScore[i]));
            props.setProperty("time_" + i, String.valueOf(bestTimeSec[i]));
            props.setProperty("enhanceUsed_" + i, String.valueOf(enhanceUsed[i]));
        }
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8)) {
            props.store(writer, "CyberPlaneGame Save Data - " + playerName);
            saveLastPlayerName(playerName);
        } catch (Exception e) {
            System.out.println("儲存存檔失敗：" + e.getMessage());
        }
    }
}

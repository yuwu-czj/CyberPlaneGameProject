# 程式碼架構與核心機制說明

本專案為以 Java Swing 打造的橫向卷軸射擊遊戲（`PlaneGameProject`），採用狀態機控管關卡流程、多玩家存檔與分層音效播放。

## 核心模組說明

### 1. `GamePanel.java`（主畫面、狀態機與戰鬥迴圈）
- **狀態管理（`GameState`）**：涵蓋 `LOGIN`、`MAP`、`PLAYING`、`QTE_INTRO`、`QTE_PLAYING`、`ENHANCE_GAME`、`STAGE_CLEAR`、`GAME_OVER`。
- **戰鬥與捲動**：管理背景雙圖捲動、進度條與 Boss 觸發時機、玩家移動（`WASD`）與可調角度射擊（`←` / `→`）、碰撞偵測與擊中閃光（`HitFlash`）。
- **異質玩法串聯**：
  - 第 3 關起支援神秘果實 QTE，完成後觸發護盾與雙倍火力超狀態。
  - 通關後提供一次性「接字母＋鍵盤打字」增強小遊戲，結算後轉化為永久攻擊力與血量上限（以 `enhanceUsed` 控管僅限首次通關進入）。
- **音效觸發分工**：
  - 一般敵機維持原有受擊音效（`sfx_enemy_hit.wav` / `sfx_shield_hit.wav`），不走隨機叫聲。
  - 擊中 Boss 時呼叫 `consumeBossHitRoarTrigger()`，僅在符合條件時隨機觸發叫聲。

### 2. `Enemy.java`（敵機與四關 Boss 行為）
- **敵機類型**：區分近戰、遠距、自爆預警（`isBomber`）、自旋彈幕（`isSpin`）與多段護盾（`shieldHits` / `shieldMax`）。
- **畫面可見性判定**：區分 `isOnScreen()` 與 `isFullyVisible()`，避免剛進場或位於邊緣的單位誤觸發受擊回饋。
- **Boss 隨機叫聲計數**：`consumeBossHitRoarTrigger()` 僅針對 `isBoss` 且可鎖定、完整在畫面內的單位累計命中次數，每 2～4 次隨機觸發 1 次叫聲。

### 3. `SoundManager.java`（BGM 混音、節流與音檔相容性）
- **分層混音與音量壓低**：QTE 與超狀態會壓低主 BGM（`BGM_DUCKED_DB`）並疊加對應音樂，結束後依狀態恢復音量。
- **高頻音效節流**：對射擊音效加入冷卻時間（`SHOOT_SFX_COOLDOWN_MS`），避免重疊蓋掉背景音樂。
- **格式相容性處理**：`openClip()` 針對非標準 PCM、位元深度或高取樣率（如部分 24-bit / 96kHz WAV）加入轉碼嘗試與例外輸出，降低 `AudioSystem` 播放失敗機率。

### 4. `LoginDialog.java`（登入與存檔篩選視窗）
- **即時篩選與捲動清單**：在名稱輸入框下方提供 `JScrollPane` 包覆的 `JList`，隨輸入即時過濾既有存檔，支援滑鼠點選／雙擊帶入與 `↑` / `↓` 鍵盤選取，兼顧建立新玩家與快速切檔。

### 5. 其餘專案元件（依實際原始碼為準）
- `PlaneGame.java`：程式進入點與主視窗建立。
- `AssetPaths.java`：圖片與音檔路徑常數定義。
- `SaveData.java`：多玩家存檔讀寫（解鎖關卡、最高分、最佳時間、永久強化與 `enhanceUsed`）。
- `Player.java`、`Bullet.java`、`EnemyBullet.java`、`HitFlash.java`、`MysteryFruit.java`、`FallingLetter.java`：玩家、子彈、特效、果實與打字小遊戲資料物件。

## 建置與執行方式

```powershell
javac -encoding UTF-8 -d out src\*.java
java -cp out PlaneGame
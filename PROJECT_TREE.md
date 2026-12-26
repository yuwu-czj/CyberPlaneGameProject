# 專案目錄結構（`PlaneGameProject`）

> 註：以下依據目前程式碼實際有載入的素材、兩張素材截圖（音檔／圖片）以及執行期產生的存檔整理；未在 `GamePanel` 中載入的圖檔（如 `bot.png`、`botm.png`、`Gemini_Generated_Image_*.png`）已略過，編譯輸出（`out/`）與存檔會由 `.gitignore` 排除。

```text
PlaneGameProject/
├── .gitignore
├── README.md
├── CODE_EXPLANATION.md
├── PROJECT_TREE.md
├── save/                      # 程式執行時自動生成（不納入 Git）
├── src/
│   ├── PlaneGame.java
│   ├── AssetPaths.java
│   ├── GamePanel.java
│   ├── Enemy.java
│   ├── SoundManager.java
│   ├── LoginDialog.java
│   ├── SaveData.java
│   ├── Player.java
│   ├── Bullet.java
│   ├── EnemyBullet.java
│   ├── HitFlash.java
│   ├── MysteryFruit.java
│   └── FallingLetter.java
└── assets/
    ├── images/
    │   ├── input.png
    │   ├── bg_login.jpeg
    │   ├── bg_map.jpeg
    │   ├── bg_enhance.jpg     # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── bg_clear.jpg       # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── bg_stage1.jpeg
    │   ├── bg_stage2.jpeg
    │   ├── bg_stage3.jpeg
    │   ├── bg_stage4.jpeg     # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── btn_stage1.png
    │   ├── btn_stage2.png
    │   ├── btn_stage3.png
    │   ├── btn_stage4.png
    │   ├── progress_frame.png # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── progress_fill.png  # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── progress_plane.png # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── planeNormal.png
    │   ├── planeUp.png
    │   ├── planeDown.png
    │   ├── player.png         # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── playerm.png        # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── bat.png
    │   ├── batm.png
    │   ├── bee.png
    │   ├── beem.png
    │   ├── jelly.png
    │   ├── jellym.png         # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── fruit.png          # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── fruitm.png         # 程式碼載入用（截圖中未見，實檔為準）
    │   ├── PowerG1.png
    │   ├── PowerG2.png
    │   ├── PowerG3.png
    │   ├── PowerS1.png
    │   ├── PowerS2.png
    │   ├── PowerS3.png
    │   ├── PowerL1.png
    │   ├── PowerL2.png
    │   ├── PowerL3.png
    │   ├── boss1.png
    │   ├── boss1m.png
    │   ├── boss2.png
    │   ├── boss2m.png
    │   ├── boss3.png
    │   ├── boss3m.png
    │   ├── boss4.png
    │   ├── boss4m.png
    │   ├── round.png
    │   ├── round2.png
    │   ├── mbullet.png
    │   ├── mbullet2.png
    │   ├── mbullet3.png
    │   ├── bullet.png
    │   ├── bullet2.png
    │   └── bullet3.png
    └── audio/
        ├── bgm_clear.wav
        ├── bgm_enhance.wav
        ├── bgm_gameover.wav
        ├── bgm_login.wav
        ├── bgm_map.wav
        ├── bgm_qte.wav
        ├── bgm_stage1.wav
        ├── bgm_stage2.wav
        ├── bgm_stage3.wav
        ├── bgm_stage4.wav
        ├── bgm_super.wav
        ├── sfx_boss_die.wav
        ├── sfx_elite_hit.wav
        ├── sfx_enemy_die.wav
        ├── sfx_enemy_hit.wav
        ├── sfx_enemy_shoot1.wav
        ├── sfx_enemy_shoot2.wav
        ├── sfx_enemy_shoot3.wav
        ├── sfx_fruit_eat.wav
        ├── sfx_player_hit.wav
        ├── sfx_player_shoot1.wav
        ├── sfx_player_shoot2.wav
        ├── sfx_player_shoot3.wav
        ├── sfx_shield_gain.wav
        └── sfx_shield_hit.wav
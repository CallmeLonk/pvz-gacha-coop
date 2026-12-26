# PVZ Gacha 0.60.0 — English & Vietnamese

**[English](#english)** · **[Tiếng Việt](#tiếng-việt)**

## English

Vietnamese and English translations of **PVZ 抽卡版 0.60.0** ("PVZ Gacha"), an Android fan game by **喵喵喵豆子** ([official 0.60 post on Bilibili](https://www.bilibili.com/en/video/BV1KRoGBWECh/)), with added 2-player co-op, dual-screen support for the AYN Thor and gamepad controls.

https://github.com/user-attachments/assets/0f62a8b4-0ea8-4433-b4fc-6e5eeb597924

![English version on the AYN Thor](https://github.com/user-attachments/assets/aecf0356-be58-43c6-b470-0cc6ebd8be43)

### Features

- **Translated**: menus, cards, almanac, shop, dialogue, and the text inside images.
- **Dual screen**: plant by touch on the bottom screen while the top screen shows the whole game.
- **2-player co-op** (dual-screen devices only): you both defend the same lawn, each with your own screen, cards and sun. Sit face to face with the device between you; the top screen flips for the other player. Tap **2 players** on the main menu. Co-op has its own save.
- **Gamepad**: works in menus and in levels.

### Install

Download **one** file from [Releases](../../releases/latest) (Android, 64-bit ARM):

- `PVZ-Gacha-EN.apk`: English
- `PVZ-Gacha-VI.apk`: Vietnamese

The two versions install over each other and keep your save. If you have the original Chinese version, uninstall it first. **Uninstalling deletes your save.**

### Gamepad

| Button | In menus | In a level |
|---|---|---|
| D-pad | Move between buttons | Move one tile |
| Left stick | Move the cursor | Move the cursor |
| Right stick | Scroll the card list | |
| A / B | Press / back | Plant / drop the card |
| X / Y | | Shovel / tap the tile |
| L1 / R1 | Change page | Change card |
| L2 / R2 | | Glove / speed up |
| Start | Start the level | Pause |

### Known limits

- Only run on an AYN Thor so far.
- Co-op has only been tested on the first levels, not on pool or roof lawns or with a gamepad. Minigames and survival are locked in co-op.

### Build

You need Python 3.12+, Java 17+, Android SDK build-tools 35+ with a platform, and Android NDK r28+ (set `ANDROID_HOME` and `ANDROID_NDK_HOME`).

1. Download the original 0.60.0 APK from the author's [Bilibili post](https://www.bilibili.com/en/video/BV1KRoGBWECh/) and save it here as `orig.apk`.
2. Create a signing key and save its password in a file named `vh.pass`:

       keytool -genkeypair -keystore vh.jks -alias vh -keyalg RSA -keysize 2048 -validity 10000

3. Build:

       python -m venv venv
       venv\Scripts\python -m pip install -r requirements.txt
       venv\Scripts\python build.py

   On macOS/Linux use `venv/bin/python`. You get `out/en.apk` and `out/vh.apk`. They are signed with your key, so they can't install over the ones from Releases.

### Credits

- Original game: **喵喵喵豆子**. The Chinese version is free on the author's [Bilibili post](https://www.bilibili.com/en/video/BV1KRoGBWECh/). Please support the author there.
- Translations and co-op: **CallmeLonk**.
- Font: [Be Vietnam Pro](https://github.com/bettergui/BeVietnamPro), OFL license ([OFL.txt](font/OFL.txt)).
- Trailer music: ["Gliding Through City Streets"](https://www.jamendo.com/track/1658707) by Kara Square, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/), extended by a short loop, volume adjusted. Sounds: ["Pop, Low, A (H1)"](https://freesound.org/people/InspectorJ/sounds/411639) by InspectorJ, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); ["Deep Whoosh #1"](https://freesound.org/people/Kinoton/sounds/351256) by Kinoton, CC0.

Non-commercial fan project, not affiliated with PopCap, EA or AYN. Plants vs. Zombies belongs to Electronic Arts. The AYN Thor name and device picture belong to AYN.

---

## Tiếng Việt

Bản dịch tiếng Việt và tiếng Anh cho **PVZ 抽卡版 0.60.0**, game fan làm trên Android của tác giả **喵喵喵豆子** ([bài đăng chính thức bản 0.60 trên Bilibili](https://www.bilibili.com/video/BV1KRoGBWECh/)). Có thêm chế độ co-op 2 người, hỗ trợ hai màn hình cho AYN Thor và điều khiển bằng tay cầm.

https://github.com/user-attachments/assets/8a014635-fc76-4ae7-81ab-6c7f8bcc536a

![Bản tiếng Việt trên AYN Thor](https://github.com/user-attachments/assets/a21a0f65-2060-4c52-9688-bc4ab34f79b8)

### Có gì trong này

- **Đã dịch**: menu, thẻ, sổ tay, cửa hàng, lời thoại và cả chữ trong hình.
- **Hai màn hình**: chạm trồng cây ở màn dưới, màn trên hiện toàn cảnh.
- **Co-op 2 người** (chỉ trên máy hai màn hình): hai người cùng giữ một sân, mỗi người có màn hình, bộ thẻ và nắng riêng. Ngồi đối diện nhau, máy để ở giữa, màn trên tự xoay về phía người kia. Bấm **2 người chơi** ở màn hình chính. Co-op có file lưu riêng.
- **Tay cầm**: dùng được trong menu và trong trận.

### Cài đặt

Tải **một** file ở [Releases](../../releases/latest) (máy Android chip ARM 64-bit):

- `PVZ-Gacha-VI.apk`: tiếng Việt
- `PVZ-Gacha-EN.apk`: tiếng Anh

Hai bản cài đè lên nhau và giữ file lưu. Nếu đang có bản gốc tiếng Trung thì phải gỡ trước. **Gỡ game là mất file lưu.**

### Tay cầm

| Nút | Trong menu | Trong trận |
|---|---|---|
| D-pad | Đi giữa các nút | Đi từng ô đất |
| Cần trái | Rê con trỏ | Rê con trỏ |
| Cần phải | Cuộn danh sách thẻ | |
| A / B | Bấm / quay lại | Trồng / bỏ thẻ |
| X / Y | | Xúc cây / bấm vào ô |
| L1 / R1 | Lật trang | Đổi thẻ |
| L2 / R2 | | Găng tay / tăng tốc |
| Start | Vào trận | Tạm dừng |

### Giới hạn

- Mới chạy trên AYN Thor.
- Co-op mới thử ở các màn đầu, chưa thử sân hồ, sân mái nhà và tay cầm. Co-op khóa minigame và sinh tồn.

### Tự dựng APK

Cần Python 3.12+, Java 17+, Android SDK build-tools 35+ kèm một platform, và Android NDK r28+ (đặt `ANDROID_HOME` và `ANDROID_NDK_HOME`).

1. Tải APK gốc 0.60.0 từ [bài đăng Bilibili](https://www.bilibili.com/video/BV1KRoGBWECh/) của tác giả, đặt tên `orig.apk` ở thư mục này.
2. Tạo khóa ký và ghi mật khẩu vào file `vh.pass`:

       keytool -genkeypair -keystore vh.jks -alias vh -keyalg RSA -keysize 2048 -validity 10000

3. Dựng:

       python -m venv venv
       venv\Scripts\python -m pip install -r requirements.txt
       venv\Scripts\python build.py

   Trên macOS/Linux dùng `venv/bin/python`. Kết quả là `out/vh.apk` và `out/en.apk`, ký bằng khóa của bạn nên không cài đè lên bản trong Releases được.

### Ghi công

- Game gốc: **喵喵喵豆子**. Bản tiếng Trung tải miễn phí ở [bài đăng Bilibili](https://www.bilibili.com/video/BV1KRoGBWECh/) của tác giả. Hãy ủng hộ tác giả ở đó.
- Bản dịch và co-op: **CallmeLonk**.
- Font, nhạc và tiếng động: xem [Credits](#credits).

Sản phẩm của người hâm mộ, phi lợi nhuận, không liên quan tới PopCap, EA hay AYN.

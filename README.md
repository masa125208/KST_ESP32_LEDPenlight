ECHONET Liteを用いたLEDペンライト回路作成および操作アプリ開発

直感的なUI作成やデバイス間処理の改善について

1.目的                                     

 課題研究にてスマートハウスを活用した実習カリキュラム作成をしている班からの依頼 によりESP32C6を使用したECHONET Lite規格に対応させる無線操作可能を目的としたペンライトを作成することとなった。

2.概要                                     

ペンライトについて

・ペンライトとはペン型の懐中電灯の総称。ペン型に大きさの定義はなく、ペンほどの大きさのものから、大型で輝度や照射範囲の広いものまで様々ある

電池式や充電式の何度も使えるものや、使い切りのケミカルライトといった化学反応で光るものもある。価格帯も100円均一からオーダーメイド仕様のものなど様々な価格帯のものもある。

・スマートハウスについて

IT技術を用いて家庭内のエアコンや照明などの機器を制御し、エネルギー消費量を最適にする住宅。従来は「太陽光発電や省エネ家電を備えた住宅」のことをスマートハウスと言っていたが、近年は、スマートハウス＝IoT機器をそろえた住宅という認識に変わりつつある。スマートハウスは消費エネルギー管理に加えIT技術やIoT機器を活用し、家事の負担軽減や防犯対策など、より安全・快適で便利な暮らしを送れる住宅という、より広い意味でつかわれるようになった。

・ ECHONET Liteについて

ECHONET Liteとは家庭やビルにある機器をネットワーク経由で操作・監視するための、日本発の規格。エアコン、ライト、太陽光発電機、蓄電池などが連携でき、メーカーを超えて共通の手法で制御できるように作られている。

今回の依頼でECHONET Lite規格への対応が条件であったため、これを採用した

・今回採用した電子部品について

 ・マイコン Seeed Studio XIAO ESP32C6

IoTデバイスを自作する際にWi-FiやBluetoothに対応したマイコンを使用することが必要になる、そしてBluetooth Low Energyに対応したものにしてバッテリーの持ちを長くすることが重要視されるのとペンライトに収まるサイズのものを使用するとなると必然的にSeeed Studio XIAO ESP32C6が選択肢になった。

 ・フルカラーLED WS2812B

LEDとしてコンパクトさやデータラインの少なさを考え WS2812B-V6を使用した

・基板の作成方法について

 学校の授業内で基板加工機を使うタイミングを作りたいのと個人的にこのペンライト作成に使える時間が多く用意できなく学校の基板加工機を使用するという方法にした。

・プログラムについて

 プログラムをArduinoIDEでClaude Codeとバイブコーディングを活用して作成した。Adafruit NeoPixelライブラリによりLEDの色・輝度を制御した。無線制御のため、ESP32C6のWi-Fi機能を用いてアクセスポイントモードとステーションモードを同時に動作させるAP+STA構成を採用した。これにより、ペンライト自身が用意するAP（PenLight_AP）への直接接続と、既存のWi-Fiネットワークへの参加の両方に対応した。外部Wi-Fi接続先は内部メモリに保存し、再起動後に復元する。mDNSによりpenlight.localの名前でWi-Fi上に機器があればすぐにアクセスできるようにした。

 また、HTTPサーバー機能を実装し、/api/status（状態取得）、/api/power（電源ON/OFF）、/api/colorIndex（プリセット色選択）、/api/color（RGB指定）、/api/effect（エフェクト選択）、/api/brightness（明るさ設定）などのAPIを記述した。Wi-Fi設定用API（/api/wifi/config 等）については、ペンライトのAP経由の接続時のみ変更を許可する制限を設けた。選択中の色・エフェクト・明るさ等の状態もメモリへ保存し、電源再投入後に前回状態から再開できるようにした。

プログラムは約600行になったため、全体は下記GitHubに掲載しています。

[https://github.com/masa125208/KST_ESP32_LEDPenlight/blob/main/code/penlight_wifi_control.ino](https://github.com/masa125208/KST_ESP32_LEDPenlight/blob/main/code/penlight_wifi_control.ino)

 ・ ECHONET Lite照明機器操作アプリ『ライトコントローラー』について

ECHONET Lite規格に対応したLED照明などを操作するためのAndroidアプリをAndroid studio Claude Codeとバイブコーディングで作成した。このアプリではLED照明のON, OFF、明るさの変更、色の変更（自由、プリセット）が選べるようになっている。

[https://github.com/masa125208/KST_ESP32_LEDPenlight](https://github.com/masa125208/KST_ESP32_LEDPenlight)

上記のGitHubにある.apkファイルを使用して実際にECHONET Lite規格に対応したLED照明などを操作できます。（二つありますがどちらも使用可能です）

3.成果・まとめ                                 

本研究では、Seeed XIAO ESP32C6とWS2812Bを用いたフルカラーLEDペンライト本体のファームウェアと、Android操作アプリケーションを試作した。ファームウェア側では、本体ボタン操作、Wi-Fi接続、HTTP APIによる遠隔制御、内蔵メモリによる状態保存を実装し、1台のペンライトに対してローカルネットワーク経由での発光制御を行える構成を示した。アプリケーション側では、デバイス探索とHTTP APIを介した操作機能を実装し、スマートフォンからペンライトの状態確認・制御を行う基本的な流れを構築した。

これにより、手元操作とWi-Fi遠隔操作を併用できるペンライト制御のプロトタイプを実現した。一方で、現状は基本機能の実装段階であり、複数台ペンライトの同時同期制御、通信遅延や接続安定性の評価、外部ネットワーク利用時の認証・通信保護、バッテリー搭載時のバッテリーの安全性確保、UI/UXの改善などが今後の課題である。

4.参考文献                                   

・この研究に関係するプログラムなどを記載しているGitHub

 [https://github.com/masa125208/KST_ESP32_LEDPenlight](https://github.com/masa125208/KST_ESP32_LEDPenlight)

・ Seeed Studio XIAO ESP32C6 入門ガイドより

 [https://wiki.seeedstudio.com/ja/xiao_esp32c6_getting_started/](https://wiki.seeedstudio.com/ja/xiao_esp32c6_getting_started/)

・ 秋月電子通商WS2812B-V6データシートより

 [https://akizukidenshi.com/goodsaffix/WS2812B-V6.pdf](https://akizukidenshi.com/goodsaffix/WS2812B-V6.pdf)

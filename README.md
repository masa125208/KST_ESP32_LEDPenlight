# ECHONET Liteを用いたLEDペンライト回路作成および操作アプリ開発

直感的なUI作成やデバイス間処理の改善について

総合電気科3年

No,13 氏名 小浦雅己

1,目的                                     

 課題研究にてスマートハウスを活用した実習カリキュラム作成をしている班からの依頼 によりESP32C6を使用した ECHONET Lite規格に対応させる無線操作可能なペンライトを作成することになった。

2,概要                                     

ペンライトについて

・ペンライトとはペン型の懐中電灯の総称。ペン型に大きさの定義はなくペンのサイズから大型で輝度や照射範囲の広いものと様々ある。

電池式や充電式の何度も使えるものや、使い切りのケミカルライトといった化学反応で光るものもある。価格帯も100円均一からオーダーメイド仕様のものなど様々な価格帯のものもある。

・スマートハウスについて

IT技術を用いて家庭内のエアコンや照明などの機器を制御し、エネルギー消費量を最適にする住宅。従来は「太陽光発電や省エネ家電を備えた住宅」のことをスマートハウスと言っていたが、近年は、スマートハウス＝IoT機器をそろえた住宅という認識に変わりつつある。スマートハウスは消費エネルギー管理に加えIT技術やIoT機器を活用し、家事の負担軽減や防犯対策など、より安全・快適で便利な暮らしを送れる住宅という、より広い意味でつかわれるようになった。

・ ECHONET Liteについて

ECHONET Liteとは家庭やビルにある危機をネットワーク経由で操作・監視するための、日本初の規格。エアコン、ライト、太陽光発電機、蓄電池などが連携でき、メーカーを超えて共通の手法で制御できるように作られている。

今回の前提条件で ECHONET Liteを使用するということなので今回はこれを使用した

・今回採用した電子部品について

 ・マイコン Seed Studio XIAO ESP32C6

 IoTデバイスを自作する際にWi-FiやBluetoothに対応したマイコンを使用することが必

 要になるのと情報を常にルーターやスマートフォンなどに送信し続けなければないので

 処理性能がマイコンの中では特に高いESP32系統のESP32C6を選定した。

 ・フルカラーLED WS2812

 LEDとしてコンパクトさやデータラインの少なさを考え WS2812B-V6を使用した

・基板の作成方法について

 学校の授業内で基板加工機を使うタイミングを作りたいのと個人的にこのペンライト作成に使える時間が多く用意できなく学校の基板加工機を使用するという方法にした。

・プログラムについて

 プログラムをArduinoIEDでClaude Codeとバイブコーディングを活用して作成した。Adafruit NeoPixelライブラリによりLEDの色・輝度を制御した。無線制御のため、ESP32C6のWi-Fi機能を用いてアクセスポイントモードとステーションモードを同時に動作させるAP+STA構成を採用した。これにより、ペンライト自身が用意するAP（PenLight_AP）への直接接続と、既存のWi-Fiネットワークへの参加の両方に対応した。外部Wi-Fi接続先は内部メモリに保存し、再起動後に復元する。mDNSによりpenlight.localの名前でWi-Fi上に機器があればすぐにアクセスできるようにした。

 また、HTTPサーバー機能を実装し、/api/status（状態取得）、/api/power（電源ON/OFF）、/api/colorIndex（プリセット色選択）、/api/color（RGB指定）、/api/effect（エフェクト選択）、/api/brightness（明るさ設定）などのAPIを記述した。Wi-Fi設定用API（/api/wifi/config 等）については、ペンライトのAP経由の接続時のみ変更を許可する制限を設けた。選択中の色・エフェクト・明るさ等の状態もメモリへ保存し、電源再投入後に前回状態から再開できるようにした。プログラムはAIに見栄えを良くさせたら600行を超えてしまったので下記のGitHubにアクセスして見てください。

[https://github.com/masa125208/KST_ESP32_LEDPenlight/blob/main/code/penlight_wifi_control.ino](https://github.com/masa125208/KST_ESP32_LEDPenlight/blob/main/code/penlight_wifi_control.ino)

 ・ ECHONET Lite照明機器操作アプリ『ライトコントローラー』について

ECHONET Lite規格に対応したLED照明などを操作するためのAndroidアプリをAndroid studio laude Codeとバイブコーディングで作成した。このアプリではLED照明のON, OFF、明るさの変更、色の変更（自由、プリセット）が選べるようになっている。

[https://github.com/masa125208/KST_ESP32_LEDPenlight](https://github.com/masa125208/KST_ESP32_LEDPenlight)

上記のGitHubにある.apkファイルを使用して実際にECHONET Lite規格に対応したLED照明などを操作できます。

3,成果・まとめ                                 

本研究では、Seeed XIAO ESP32C6とWS2812Bを用いたフルカラーLEDペンライト本体のファームウェアと、Android操作アプリケーションを試作した。ファームウェア側では、本体ボタン操作、Wi-Fi接続、HTTP APIによる遠隔制御、内蔵メモリによる状態保存を実装し、1台のペンライトに対してローカルネットワーク経由での発光制御を行える構成を示した。アプリケーション側では、デバイス探索とHTTP APIを介した操作機能を実装し、スマートフォンからペンライトの状態確認・制御を行う基本的な流れを構築した。

これにより、手元操作とWi-Fi遠隔操作を併用できるペンライト制御のプロトタイプを実現した。一方で、現状は基本機能の実装段階であり、複数台ペンライトの同時同期制御、通信遅延や接続安定性の評価、外部ネットワーク利用時の認証・通信保護、UI/UXの改善などが今後の課題である。

4,参考文献                                   

・この研究に関係するプログラムなどを記載しているGitHub

 [https://github.com/masa125208/KST_ESP32_LEDPenlight](https://github.com/masa125208/KST_ESP32_LEDPenlight)

・ Seeed Studio XIAO ESP32C6 入門ガイドより

 [https://wiki.seeedstudio.com/ja/xiao_esp32c6_getting_started/](https://wiki.seeedstudio.com/ja/xiao_esp32c6_getting_started/)

・ 秋月電子通商WS2812B-V6データシートより

 [https://akizukidenshi.com/goodsaffix/WS2812B-V6.pdf](https://akizukidenshi.com/goodsaffix/WS2812B-V6.pdf)

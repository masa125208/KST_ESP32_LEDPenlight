/*
  ============================================================
   フルカラーLEDペンライト 参考制御プログラム（Wi-Fi版 / 外部Wi-Fi対応）//
  ============================================================
  対象基板: Seeed XIAO ESP32C6 + WS2812B-F5 (1灯)

  ピン割当:
    D0 : WS2812B データライン（直列抵抗 R4=330Ωを経由して接続）
    D1 : SW2（色選択ボタン、押下でGNDに短絡 / 内部プルアップ使用）
    D2 : SW3（エフェクト選択・電源ボタン、同上）

  本体ボタン操作:
    - SW2 短押し        : プリセットカラーを順番に切り替え
    - SW2 長押し(1秒以上): 原色レインボーモードに切替
                           （赤・黄・緑・シアン・青・マゼンタの純色だけを巡回）
    - SW3 短押し        : 発光エフェクトを順番に切り替え
                           （単色 → レインボー → ブリージング → 点滅）
    - SW3 長押し(1秒以上): 電源ON/OFF（フェードイン／フェードアウト）

  設定の保存:
    最後に選んだ色・エフェクト・明るさ、および外部Wi-Fiの接続先は
    ESP32 内蔵の不揮発メモリ(NVS)に保存され、電源を切って再度入れても
    前回の状態から再開します。

  必要ライブラリ（Arduino IDE の「ライブラリマネージャ」からインストール）:
    - Adafruit NeoPixel 　　　　LEDを動かすのに必須
    - ArduinoJson （v6系）　　　 データのやり取りに必要
    - WebServer, WiFi, ESPmDNS, Preferences は ESP32ボードパッケージに標準同梱

  ボード設定:
    Arduino IDE で "XIAO_ESP32C6" ボードを選択してください。
    （Boards Manager で "esp32 by Espressif Systems" をインストール後、
      Tools > Board > esp32 > XIAO_ESP32C6 を選択）
  ============================================================
*/

#include <Adafruit_NeoPixel.h>
#include <Preferences.h>
#include <WiFi.h>
#include <WebServer.h>
#include <ESPmDNS.h>
#include <ArduinoJson.h>

// ---------------- ピン設定 ----------------
#define LED_PIN     D0
#define SW2_PIN     D1
#define SW3_PIN     D2
#define NUM_LEDS    1   // LEDを増やす場合はここを変更（配線の対応も必要）

Adafruit_NeoPixel strip(NUM_LEDS, LED_PIN, NEO_GRB + NEO_KHZ800);
Preferences prefs;

// ---------------- Wi-Fi / HTTPサーバー設定 ----------------
const char* AP_SSID     = "PenLight_AP";
const char* AP_PASSWORD = "penlight123";  // WPA2は8文字以上必須
WebServer server(80);

// 外部Wi-Fi（STA）
// NVSに保存された設定が無い場合のみ、ここの値を初期値として使います。
// 空文字("")のままなら、API(/api/wifi/config)で設定するまでSTAは使いません。
const char* DEFAULT_STA_SSID = "WIFISSID";//Wi-Fiの名前を入力ESP32は2.4GHzしか使えないのでテザリングとかして使ってください
const char* DEFAULT_STA_PASS = "WIFIPASS";//Wi-Fiのパスワードを入力

const char* MDNS_HOST = "penlight";             // → http://penlight.local/
const unsigned long STA_RETRY_MS = 15000;       // 未接続時の再接続間隔

String staSsid = "";//再度Wi-Fi繋ぐときにここにパスワードとかが入る
String staPass = "";
bool staWasConnected = false;
unsigned long staLastAttempt = 0;

// ---------------- カラー定義 ----------------
struct RGBColor { uint8_t r, g, b; const char* name; };

RGBColor colorList[] = {
  {255,   0,   0, "レッド"},
  {255,  80,   0, "オレンジ"},
  {255, 200,   0, "イエロー"},
  {  0, 255,   0, "グリーン"},
  {  0, 200, 255, "シアン"},
  {  0,   0, 255, "ブルー"},
  {150,   0, 255, "パープル"},
  {255,   0, 150, "ピンク"},
  {255, 255, 255, "ホワイト"},
};
const uint8_t NUM_COLORS = sizeof(colorList) / sizeof(colorList[0]);

// SW2長押し／原色レインボーで使う純色（6色）
RGBColor primaryColors[] = {
  {255,   0,   0, "レッド"},
  {255, 255,   0, "イエロー"},
  {  0, 255,   0, "グリーン"},
  {  0, 255, 255, "シアン"},
  {  0,   0, 255, "ブルー"},
  {255,   0, 255, "マゼンタ"},
};
const uint8_t NUM_PRIMARY = sizeof(primaryColors) / sizeof(primaryColors[0]);

// アプリからRGBを直接指定した場合に使うカスタムカラー
RGBColor customColor = {255, 255, 255, "カスタム"};
bool usingCustomColor = false;

// ---------------- エフェクト定義 ----------------
// EFFECT_RAINBOW_PRIMARY はSW3の順送りには含めず、SW2長押し／アプリ専用とする
enum EffectMode { EFFECT_SOLID = 0, EFFECT_RAINBOW, EFFECT_BREATHING, EFFECT_BLINK, EFFECT_RAINBOW_PRIMARY, EFFECT_COUNT };
const uint8_t EFFECT_CYCLE_COUNT = 4; // SW3で順送りする通常エフェクトの数
const char* effectNames[] = {"単色", "レインボー", "ブリージング", "点滅", "原色レインボー"};

// ---------------- 状態変数 ----------------
uint8_t  colorIndex   = 0;
uint8_t  effectIndex  = EFFECT_SOLID;
bool     powerOn      = true;
uint8_t  brightness   = 150;   // 0-255

// ボタン読み取り用（デバウンス処理）
bool sw2Stable = HIGH, sw3Stable = HIGH;
bool sw2LastReading = HIGH, sw3LastReading = HIGH;
unsigned long sw2LastDebounce = 0, sw3LastDebounce = 0;
const unsigned long DEBOUNCE_MS = 40;

// SW2長押し検出用
unsigned long sw2PressStart = 0;
bool sw2LongPressHandled = false;

// SW3長押し検出用
unsigned long sw3PressStart = 0;
bool sw3LongPressHandled = false;
const unsigned long LONG_PRESS_MS = 1000;

// エフェクト用タイマー
unsigned long effectTimer = 0;
uint16_t rainbowHue = 0;
int16_t breathVal = 0;
int8_t breathDir = 1;
bool blinkState = true;

// 原色レインボー用の状態
uint8_t primaryIndex = 0;
bool primaryInTransition = false;
unsigned long primaryPhaseStart = 0;
const unsigned long PRIMARY_HOLD_MS = 800;       // 各原色で留まる時間
const unsigned long PRIMARY_TRANSITION_MS = 250; // 次の原色へ移る時間

// ============================================================//
void setup() {
  Serial.begin(115200);

  pinMode(SW2_PIN, INPUT_PULLUP);
  pinMode(SW3_PIN, INPUT_PULLUP);

  strip.begin();
  strip.setBrightness(brightness);
  strip.show();

  // 前回の設定をNVSから復元
  prefs.begin("penlight", false);
  colorIndex  = prefs.getUChar("color", 0);
  effectIndex = prefs.getUChar("effect", EFFECT_SOLID);
  brightness  = prefs.getUChar("bright", 150);
  staSsid     = prefs.getString("sta_ssid", DEFAULT_STA_SSID);
  staPass     = prefs.getString("sta_pass", DEFAULT_STA_PASS);

  if (colorIndex  >= NUM_COLORS)   colorIndex  = 0;
  if (effectIndex >= EFFECT_COUNT) effectIndex = EFFECT_SOLID;

  strip.setBrightness(brightness);
  resetEffectState();
  applySolidColor();
  fadeIn();

  setupWiFi();

  Serial.println("ペンライト起動完了");
}

// ============================================================
void loop() {
  handleSW2();
  handleSW3();
  server.handleClient();
  handleStaConnection();

  if (powerOn) {
    switch (effectIndex) {
      case EFFECT_SOLID:     runSolid();     break;
      case EFFECT_RAINBOW:   runRainbow();   break;
      case EFFECT_BREATHING: runBreathing(); break;
      case EFFECT_BLINK:     runBlink();     break;
      case EFFECT_RAINBOW_PRIMARY: runRainbowPrimary(); break;
    }
  }
}

// ================= Wi-Fi / HTTPサーバー =================
void setupWiFi() {
  WiFi.persistent(false);            // Wi-Fi設定はこちらでNVS管理するので、Wi-Fiライブラリ側の保存は不要
  WiFi.mode(WIFI_AP_STA);            // AP と STA を同時に使う
  WiFi.setHostname(MDNS_HOST);
  WiFi.setAutoReconnect(true);

  WiFi.softAP(AP_SSID, AP_PASSWORD);
  Serial.print("Wi-Fi APを起動しました。SSID: ");
  Serial.print(AP_SSID);
  Serial.print(" / IPアドレス: ");
  Serial.println(WiFi.softAPIP());

  // 保存済みの外部Wi-Fiがあれば接続開始（ノンブロッキング）
  startStaConnect();

  server.on("/api/status",     HTTP_GET, handleStatus);
  server.on("/api/power",      HTTP_GET, handlePower);
  server.on("/api/colorIndex", HTTP_GET, handleColorIndex);
  server.on("/api/color",      HTTP_GET, handleColorRGB);
  server.on("/api/effect",     HTTP_GET, handleEffect);
  server.on("/api/brightness", HTTP_GET, handleBrightness);

  // 外部Wi-Fi設定用
  server.on("/api/wifi/status", HTTP_GET, handleWifiStatus);
  server.on("/api/wifi/config", HTTP_ANY, handleWifiConfig);
  server.on("/api/wifi/clear",  HTTP_ANY, handleWifiClear);

  server.onNotFound([]() {
    server.send(404, "text/plain", "Not Found");
  });

  server.begin();
  Serial.println("HTTPサーバーを起動しました");
}

// ---------- 外部Wi-Fi(STA)の接続管理 ----------
void startStaConnect() {
  if (staSsid.length() == 0) return;
  Serial.printf("外部Wi-Fiへ接続開始: %s\n", staSsid.c_str());
  WiFi.begin(staSsid.c_str(), staPass.c_str());
  staLastAttempt = millis();
}

void startMdns() {
  MDNS.end(); // 二重起動防止
  if (MDNS.begin(MDNS_HOST)) {
    MDNS.addService("http", "tcp", 80);
    Serial.printf("mDNS開始: http://%s.local/\n", MDNS_HOST);
  } else {
    Serial.println("mDNSの開始に失敗しました");
  }
}

// loop()から毎回呼ぶ。ブロックせず、状態変化の検出と再接続だけ行う
void handleStaConnection() {
  if (staSsid.length() == 0) return;

  bool connected = (WiFi.status() == WL_CONNECTED);

  if (connected && !staWasConnected) {
    staWasConnected = true;
    Serial.print("外部Wi-Fiに接続しました。IPアドレス: ");
    Serial.println(WiFi.localIP());
    startMdns();
  } else if (!connected && staWasConnected) {
    staWasConnected = false;
    MDNS.end();
    Serial.println("外部Wi-Fiから切断されました");
  }

  // 未接続のまま一定時間たったら再試行
  if (!connected && (millis() - staLastAttempt) > STA_RETRY_MS) {
    Serial.println("外部Wi-Fiへ再接続を試行します");
    WiFi.begin(staSsid.c_str(), staPass.c_str());
    staLastAttempt = millis();
  }
}

// SoftAP(PenLight_AP)経由で届いたリクエストか判定
// → 外部ネットワーク上の他人にWi-Fi設定を書き換えられるのを防ぐ
bool isFromSoftAP() {
  return server.client().localIP() == WiFi.softAPIP();
}

void sendWifiStatusJson() {
  StaticJsonDocument<512> doc;
  bool connected = (WiFi.status() == WL_CONNECTED);

  doc["apSsid"]        = AP_SSID;
  doc["apIp"]          = WiFi.softAPIP().toString();
  doc["staConfigured"] = (staSsid.length() > 0);
  doc["staSsid"]       = staSsid;
  doc["staConnected"]  = connected;
  doc["staIp"]         = connected ? WiFi.localIP().toString() : "";
  doc["rssi"]          = connected ? WiFi.RSSI() : 0;
  doc["mdns"]          = String(MDNS_HOST) + ".local";

  String out;
  serializeJson(doc, out);
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", out);
}

void handleWifiStatus() {
  sendWifiStatusJson();
}

void handleWifiConfig() {
  if (!isFromSoftAP()) {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.send(403, "application/json",
                "{\"error\":\"Wi-Fi設定はPenLight_AP経由でのみ変更できます\"}");
    return;
  }

  String ssid = server.arg("ssid");
  String pass = server.arg("pass");

  // SSIDは1〜32バイト、パスワードは0(オープン)または8〜63文字
  if (ssid.length() == 0 || ssid.length() > 32 ||
      pass.length() > 63 || (pass.length() > 0 && pass.length() < 8)) {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.send(400, "application/json",
                "{\"error\":\"ssid(1-32文字)とpass(空または8-63文字)を指定してください\"}");
    return;
  }

  staSsid = ssid;
  staPass = pass;
  prefs.putString("sta_ssid", staSsid);
  prefs.putString("sta_pass", staPass);
  staWasConnected = false;

  // 接続処理でAPのチャンネルが変わる場合があるため、先にレスポンスを返してから接続する
  sendWifiStatusJson();
  server.client().flush();

  WiFi.disconnect(false);
  startStaConnect();
}

void handleWifiClear() {
  if (!isFromSoftAP()) {
    server.sendHeader("Access-Control-Allow-Origin", "*");
    server.send(403, "application/json",
                "{\"error\":\"Wi-Fi設定はPenLight_AP経由でのみ変更できます\"}");
    return;
  }

  staSsid = "";
  staPass = "";
  prefs.remove("sta_ssid");
  prefs.remove("sta_pass");
  staWasConnected = false;
  MDNS.end();
  WiFi.disconnect(false);

  sendWifiStatusJson();
}

// ---------- ペンライト操作API ----------
RGBColor getCurrentColor() {
  return usingCustomColor ? customColor : colorList[colorIndex];
}

void sendStatusJson() {
  StaticJsonDocument<256> doc;
  RGBColor c = getCurrentColor();

  doc["power"]       = powerOn;
  doc["colorIndex"]  = colorIndex;
  doc["colorName"]   = c.name;
  doc["r"]           = c.r;
  doc["g"]           = c.g;
  doc["b"]           = c.b;
  doc["customColor"] = usingCustomColor;
  doc["effectIndex"] = effectIndex;
  doc["effectName"]  = effectNames[effectIndex];
  doc["brightness"]  = brightness;

  String out;
  serializeJson(doc, out);
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", out);
}

void handleStatus() {
  sendStatusJson();
}

void handlePower() {
  if (server.hasArg("on")) {
    bool on = server.arg("on").toInt() != 0;
    if (on != powerOn) togglePower();
  }
  sendStatusJson();
}

void handleColorIndex() {
  if (server.hasArg("index")) {
    int idx = server.arg("index").toInt();
    if (idx >= 0 && idx < NUM_COLORS) {
      colorIndex = idx;
      usingCustomColor = false;
      prefs.putUChar("color", colorIndex);
      if (powerOn && effectIndex == EFFECT_SOLID) applySolidColor();
    }
  }
  sendStatusJson();
}

void handleColorRGB() {
  if (server.hasArg("r") && server.hasArg("g") && server.hasArg("b")) {
    customColor.r = constrain(server.arg("r").toInt(), 0, 255);
    customColor.g = constrain(server.arg("g").toInt(), 0, 255);
    customColor.b = constrain(server.arg("b").toInt(), 0, 255);
    usingCustomColor = true;
    effectIndex = EFFECT_SOLID;
    prefs.putUChar("effect", effectIndex);
    if (powerOn) applySolidColor();
  }
  sendStatusJson();
}

void handleEffect() {
  if (server.hasArg("index")) {
    int idx = server.arg("index").toInt();
    if (idx >= 0 && idx < EFFECT_COUNT) {
      effectIndex = idx;
      prefs.putUChar("effect", effectIndex);
      resetEffectState();
      if (powerOn && effectIndex == EFFECT_SOLID) applySolidColor();
    }
  }
  sendStatusJson();
}

void handleBrightness() {
  if (server.hasArg("value")) {
    brightness = constrain(server.arg("value").toInt(), 0, 255);
    strip.setBrightness(brightness);
    prefs.putUChar("bright", brightness);
    if (powerOn && effectIndex == EFFECT_SOLID) applySolidColor();
  }
  sendStatusJson();
}

// ================= SW2: 色選択 / 長押しで原色レインボー =================
void handleSW2() {
  bool reading = digitalRead(SW2_PIN);
  if (reading != sw2LastReading) sw2LastDebounce = millis();

  if ((millis() - sw2LastDebounce) > DEBOUNCE_MS) {
    if (reading != sw2Stable) {
      sw2Stable = reading;
      if (sw2Stable == LOW) {              // 押された瞬間
        sw2PressStart = millis();
        sw2LongPressHandled = false;
      } else {                             // 離された瞬間
        if (!sw2LongPressHandled && powerOn) {  // 短押し = 色を順送り
          colorIndex = (colorIndex + 1) % NUM_COLORS;
          usingCustomColor = false;
          prefs.putUChar("color", colorIndex);
          Serial.printf("色を変更: %s\n", colorList[colorIndex].name);
          if (effectIndex == EFFECT_SOLID) applySolidColor();
        }
      }
    }
  }

  // 長押し判定（押しっぱなしの間、継続的にチェック）
  if (sw2Stable == LOW && !sw2LongPressHandled && powerOn &&
      (millis() - sw2PressStart) > LONG_PRESS_MS) {
    sw2LongPressHandled = true;
    activatePrimaryRainbow();
  }

  sw2LastReading = reading;
}
//
void activatePrimaryRainbow() {
  effectIndex = EFFECT_RAINBOW_PRIMARY;
  prefs.putUChar("effect", effectIndex);
  Serial.println("エフェクトを変更: 原色レインボー");
  resetEffectState();
}

// ================= SW3: エフェクト切替 / 電源 =================
void handleSW3() {
  bool reading = digitalRead(SW3_PIN);
  if (reading != sw3LastReading) sw3LastDebounce = millis();

  if ((millis() - sw3LastDebounce) > DEBOUNCE_MS) {
    if (reading != sw3Stable) {
      sw3Stable = reading;
      if (sw3Stable == LOW) {          // 押された瞬間
        sw3PressStart = millis();
        sw3LongPressHandled = false;
      } else {                         // 離された瞬間
        if (!sw3LongPressHandled && powerOn) {  // 短押し = エフェクト切替
          effectIndex = (effectIndex + 1) % EFFECT_CYCLE_COUNT;
          prefs.putUChar("effect", effectIndex);
          Serial.printf("エフェクトを変更: %s\n", effectNames[effectIndex]);
          resetEffectState();
          if (effectIndex == EFFECT_SOLID) applySolidColor();
        }
      }
    }
  }

  // 長押し判定（押しっぱなしの間、継続的にチェック）
  if (sw3Stable == LOW && !sw3LongPressHandled &&
      (millis() - sw3PressStart) > LONG_PRESS_MS) {
    sw3LongPressHandled = true;
    togglePower();
  }

  sw3LastReading = reading;
}

// ================= 電源トグル =================
void togglePower() {
  if (powerOn) {
    fadeOut();
    powerOn = false;
    Serial.println("電源OFF");
  } else {
    powerOn = true;
    Serial.println("電源ON");
    resetEffectState();
    if (effectIndex == EFFECT_SOLID) applySolidColor();
    fadeIn();
  }
}

void fadeIn() {
  RGBColor c = getCurrentColor();
  for (int b = 0; b <= brightness; b += 5) {
    strip.setBrightness(b);
    strip.setPixelColor(0, strip.Color(c.r, c.g, c.b));
    strip.show();
    delay(10);
  }
}

void fadeOut() {
  RGBColor c = getCurrentColor();
  for (int b = brightness; b >= 0; b -= 5) {
    strip.setBrightness(b);
    strip.setPixelColor(0, strip.Color(c.r, c.g, c.b));
    strip.show();
    delay(10);
  }
  strip.setPixelColor(0, 0);
  strip.show();
  strip.setBrightness(brightness); // 次回点灯用に明るさは戻しておく
}

// ================= エフェクト =================
void resetEffectState() {
  rainbowHue = 0;
  breathVal = 0;
  breathDir = 1;
  blinkState = true;
  effectTimer = millis();

  primaryIndex = 0;
  primaryInTransition = false;
  primaryPhaseStart = millis();
}

void applySolidColor() {
  RGBColor c = getCurrentColor();
  strip.setPixelColor(0, strip.Color(c.r, c.g, c.b));
  strip.show();
}

void runSolid() {
  // 単色モードはボタン／API操作時のみ再描画すればよいため、ここでは何もしない
}

void runRainbow() {
  if (millis() - effectTimer < 15) return;
  effectTimer = millis();

  uint32_t color = strip.gamma32(strip.ColorHSV(rainbowHue));
  strip.setPixelColor(0, color);
  strip.show();

  rainbowHue += 300; // 0-65535の範囲でHueを進める
}

void runBreathing() {
  if (millis() - effectTimer < 15) return;
  effectTimer = millis();

  breathVal += breathDir * 4;
  if (breathVal >= 255) { breathVal = 255; breathDir = -1; }
  if (breathVal <= 0)   { breathVal = 0;   breathDir = 1;  }

  RGBColor c = getCurrentColor();
  uint8_t scale = breathVal;
  strip.setPixelColor(0, strip.Color(
    (uint8_t)((c.r * scale) / 255),
    (uint8_t)((c.g * scale) / 255),
    (uint8_t)((c.b * scale) / 255)
  ));
  strip.show();
}

void runRainbowPrimary() {
  unsigned long elapsed = millis() - primaryPhaseStart;

  if (!primaryInTransition) {
    // 原色で留まっている時間
    RGBColor c = primaryColors[primaryIndex];
    strip.setPixelColor(0, strip.Color(c.r, c.g, c.b));
    strip.show();

    if (elapsed >= PRIMARY_HOLD_MS) {
      primaryInTransition = true;
      primaryPhaseStart = millis();
    }
  } else {
    // 次の原色へ短時間で滑らかに移行
    uint8_t nextIndex = (primaryIndex + 1) % NUM_PRIMARY;
    float t = (float)elapsed / (float)PRIMARY_TRANSITION_MS;
    if (t >= 1.0) t = 1.0;

    RGBColor from = primaryColors[primaryIndex];
    RGBColor to   = primaryColors[nextIndex];

    uint8_t r = from.r + (int16_t)((to.r - from.r) * t);
    uint8_t g = from.g + (int16_t)((to.g - from.g) * t);
    uint8_t b = from.b + (int16_t)((to.b - from.b) * t);

    strip.setPixelColor(0, strip.Color(r, g, b));
    strip.show();

    if (t >= 1.0) {
      primaryIndex = nextIndex;
      primaryInTransition = false;
      primaryPhaseStart = millis();
    }
  }
}

void runBlink() {
  if (millis() - effectTimer < 300) return;
  effectTimer = millis();

  blinkState = !blinkState;
  RGBColor c = getCurrentColor();
  if (blinkState) {
    strip.setPixelColor(0, strip.Color(c.r, c.g, c.b));
  } else {
    strip.setPixelColor(0, 0);
  }
  strip.show();
}//

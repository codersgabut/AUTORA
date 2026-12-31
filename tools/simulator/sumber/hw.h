#pragma once
#include <string>
#include <cstring>
#include <cstdint>
#include <cstdio>
#include <cstdarg>
#include <cmath>
#include <cstdlib>
#include <algorithm>
#include <strings.h>
#include <functional>
using std::isfinite;
#define PROGMEM
#define F(x) x
typedef char __FlashStringHelper;
#ifndef ESP32
#define ESP32 1
#endif
#define PSTR(x) x
#define snprintf_P snprintf
#define strncpy_P strncpy
#define strlen_P strlen
#define FPSTR(x) x
#define CHANGE 3
extern void(*gIsr)(); extern void(*gIsrVib)(); inline void attachInterrupt(int p,void(*f)(),int){(p==6?gIsrVib:gIsr)=f;} inline void noInterrupts(){} inline void interrupts(){}
#define pgm_read_byte(p) (*(const char*)(p))
#define HIGH 1
#define LOW 0
#define INPUT 0
#define OUTPUT 1
#define INPUT_PULLUP 2
#define INPUT_PULLDOWN 3
#define ADC_11db 3
#define RTC_NOINIT_ATTR
#define IRAM_ATTR
#define ARDUINO_USB_CDC_ON_BOOT 1
#define constrain(x,a,b) ((x)<(a)?(a):((x)>(b)?(b):(x)))
typedef int portMUX_TYPE;
#define portMUX_INITIALIZER_UNLOCKED 0
#define portENTER_CRITICAL(x) (void)(x)
#define portEXIT_CRITICAL(x) (void)(x)
#define digitalPinToInterrupt(x) (x)
extern unsigned long gNow; extern int gPin[64]; extern int gAdc[64]; extern float gVolt; extern unsigned long gRf; extern int gRssi; extern int gWifi; extern int gWifiRssi; extern int gRestart; extern int gReset; extern uint8_t gShift,gLatch;
inline unsigned long millis(){return gNow;} extern unsigned long gUs; inline unsigned long micros(){return gNow*1000+gUs;}
inline void delay(int){} inline void delayMicroseconds(int){} inline void yield(){}
inline void pinMode(int,int){} inline void analogReadResolution(int){} inline void analogSetAttenuation(int){} inline void setCpuFrequencyMhz(int){}
void digitalWrite(int p,int v); inline int digitalRead(int p){return gPin[p];}
inline int analogRead(int p){return gAdc[p];}
inline uint32_t analogReadMilliVolts(int){return gVolt<0.6f?0:(uint32_t)((gVolt-0.37f)/7.66667f*1000);}
inline float temperatureRead(){return 41;}
static inline bool isDigit(int c){return c>=48&&c<=57;}
struct String{String(const uint8_t*p,size_t n):s((const char*)p,n){}String(const char*p,size_t n):s(p,n){}std::string s;String(){}String(const char*c):s(c?c:""){}String(const std::string&c):s(c){}String(int v):s(std::to_string(v)){}String(unsigned v):s(std::to_string(v)){}String(unsigned long v):s(std::to_string(v)){}String(long v):s(std::to_string(v)){}
String(float f,int d){char b[32];snprintf(b,32,"%.*f",d,f);s=b;}
void reserve(int){} bool startsWith(const char*p)const{return s.rfind(p,0)==0;} void remove(int a,int n){s.erase(a,n);} void toLowerCase(){for(auto&c:s)c=tolower(c);} void toUpperCase(){for(auto&c:s)c=toupper(c);} void setCharAt(int i,char c){s[i]=c;} bool equals(const String&o)const{return s==o.s;}
 void replace(const char*a,const char*b){size_t p=0;std::string A=a,B=b;while((p=s.find(A,p))!=std::string::npos){s.replace(p,A.size(),B);p+=B.size();}} int indexOf(const char*c)const{auto p=s.find(c);return p==std::string::npos?-1:(int)p;} size_t length()const{return s.size();} char operator[](size_t i)const{return s[i];}
String&operator+=(const String&o){s+=o.s;return*this;}String&operator+=(char c){s+=c;return*this;}
const char*c_str()const{return s.c_str();}
void trim(){while(!s.empty()&&isspace(s.back()))s.pop_back();while(!s.empty()&&isspace(s[0]))s.erase(0,1);}
bool equalsIgnoreCase(const String&o)const{return !strcasecmp(s.c_str(),o.c_str());}
char charAt(size_t i)const{return i<s.size()?s[i]:0;}String substring(int a)const{return s.substr(std::min((size_t)a,s.size()));}String substring(int a,int b)const{return s.substr(a,b-a);}
int indexOf(char c,size_t from=0)const{auto p=s.find(c,from);return p==std::string::npos?-1:(int)p;}long toInt()const{return atol(s.c_str());}};
inline String operator+(const String&a,const String&b){return String(a.s+b.s);}

inline String operator+(const char*a,const String&b){return String(std::string(a)+b.s);}
void logPut(const char*);
struct IPAddress;
struct SerialT{void begin(int){}int available(){return 0;}int read(){return -1;}operator bool()const{return true;}
 void print(const char*c){logPut(c);}void print(const String&c){logPut(c.c_str());}void print(char c){char b[2]={c,0};logPut(b);}
 void print(int v){p("%d",v);}void print(unsigned char v){p("%d",v);}void print(signed char v){p("%d",v);}void print(short v){p("%d",v);}void print(unsigned short v){p("%d",v);}void print(bool v){p("%d",v);}void print(float v,int d=2){print((double)v,d);}void print(const IPAddress&);void print(unsigned v){p("%u",v);}void print(long v){p("%ld",v);}void print(unsigned long v){p("%lu",v);}void print(double v,int d=2){char b[32];snprintf(b,32,"%.*f",d,v);logPut(b);}
 void println(){logPut("\n");}template<class T>void println(T v){print(v);logPut("\n");}template<class T>void println(T v,int d){print(v,d);logPut("\n");}
 template<class...A>void printf(const char*f,A...a){p(f,a...);}
 template<class...A>void p(const char*f,A...a){char b[256];snprintf(b,256,f,a...);logPut(b);}}; extern SerialT Serial;
struct Ticker{unsigned long at=0,per=0;void(*fn)()=nullptr;Ticker*nx;static Ticker*&head(){static Ticker*h=nullptr;return h;}Ticker(){nx=head();head()=this;}
 void detach(){fn=nullptr;per=0;}void once_ms(uint32_t ms,void(*f)()){fn=f;per=0;at=gNow+ms;}void attach_ms(uint32_t ms,void(*f)()){fn=f;per=ms;at=gNow+ms;}static void poll(){for(Ticker*t=head();t;t=t->nx)if(t->fn&&(long)(gNow-t->at)>=0){auto f=t->fn;if(t->per)t->at=gNow+t->per;else t->fn=nullptr;f();}}};
struct IPAddress{int v=0;IPAddress(){}IPAddress(int){}IPAddress(int,int,int,int){}bool operator==(const IPAddress&o)const{return v==o.v;}operator uint32_t()const{return (uint32_t)v;}String toString()const{return String("0.0.0.0");}};
inline void SerialT::print(const IPAddress&){logPut("192.168.43.10");}
enum wl_status_t{WL_IDLE_STATUS=0,WL_NO_SSID_AVAIL=1,WL_CONNECTED=3,WL_CONNECT_FAILED=4,WL_CONNECTION_LOST=5,WL_DISCONNECTED=6};
enum{WIFI_OFF=0,WIFI_STA=1,WIFI_AP=2};enum{WIFI_POWER_15dBm=1,WIFI_POWER_17dBm=2,WIFI_POWER_8_5dBm,WIFI_POWER_11dBm,WIFI_POWER_13dBm,WIFI_POWER_19_5dBm};
struct WiFiT{int m=0;uint8_t bssid[6]={0xAA,0xBB,0xCC,0xDD,0xEE,0xFF};String macAddress(){return String("00:11:22:33:44:55");}wl_status_t status(){return gWifi?WL_CONNECTED:WL_DISCONNECTED;}int RSSI(){return gWifi?gWifiRssi:0;}uint8_t* BSSID(){return gWifi?bssid:nullptr;}int getMode(){return m;}void mode(int x){m=x;}template<class...A>void begin(A...){}template<class...A>void disconnect(A...){}
 template<class...A>void softAP(A...){}template<class...A>void softAPConfig(A...){}void softAPdisconnect(bool){}int softAPgetStationNum(){return 0;}void setSleep(bool){}void persistent(bool){}void setAutoReconnect(bool){}void setHostname(const char*){}void setTxPower(int){}IPAddress localIP(){return IPAddress();}IPAddress gatewayIP(){return IPAddress();}void macAddress(uint8_t*m){for(int i=0;i<6;i++)m[i]=i*17+3;}}; extern WiFiT WiFi;
struct MDNST{template<class...A>void addService(A...){}template<class...A>void addServiceTxt(A...){}bool begin(const char*){return true;}void end(){}}; extern MDNST MDNS;
struct WiFiUDP{bool begin(int){return true;}void stop(){}int parsePacket(){return 0;}int read(char*,int){return 0;}IPAddress remoteIP(){return IPAddress();}int remotePort(){return 0;}template<class...A>void beginPacket(A...){}template<class...A>void write(A...){}void endPacket(){}};
#define WEBSOCKETS_SERVER_CLIENT_MAX 5
enum WStype_t{WStype_ERROR,WStype_DISCONNECTED,WStype_CONNECTED,WStype_TEXT};
struct WebSocketsServer{WebSocketsServer(int){}IPAddress remoteIP(int){return IPAddress();}void begin(){}void close(){}void loop(){}int connectedClients(){return 0;}template<class T>void onEvent(T){}template<class...A>void enableHeartbeat(A...){}void disconnect(int){}template<class...A>bool sendTXT(A&&...){return true;}};
class RCSwitch{static void handleInterrupt(){}public:bool available(){return gRf!=0;}unsigned long getReceivedValue(){return gRf;}void resetAvailable(){gRf=0;}void enableReceive(int){}void disableReceive(){}void setReceiveTolerance(int){}};
enum{HTTP_GET=1,HTTP_POST=3,HTTP_ANY=0};enum{UPLOAD_FILE_START,UPLOAD_FILE_WRITE,UPLOAD_FILE_END,UPLOAD_FILE_ABORTED};
struct HTTPUpload{int status=0;size_t totalSize=0,currentSize=0;uint8_t*buf=nullptr;String filename;};
struct NetCl{IPAddress remoteIP(){return IPAddress();}void stop(){}};
struct WebServer{WebServer(int){}typedef std::function<void()> H;HTTPUpload up;void on(const char*,int,H){}void on(const char*,int,H,H){}void on(const String&,int,H){}void on(const String&,int,H,H){}void onNotFound(H){}void collectHeaders(const char**,size_t){}void begin(){}void handleClient(){}
 String uri(){return String("");}int method(){return 1;}String arg(const char*){return String("");}bool hasArg(const char*){return false;}String header(const char*){return String("");}bool hasHeader(const char*){return false;}template<class...A>void sendHeader(A&&...){}template<class...A>void send(A&&...){}template<class...A>void send_P(A&&...){}HTTPUpload&upload(){return up;}NetCl client(){return NetCl();}};
#define UPDATE_SIZE_UNKNOWN 0
#define U_FLASH 0
struct Upd{template<class...A>bool begin(A...){return false;}void setMD5(const char*){}int getError(){return 9;}bool hasError(){return true;}void abort(){}size_t write(uint8_t*,size_t){return 0;}bool end(bool){return false;}}; extern Upd Update;
struct EE{void begin(int){}void end(){}void commit(){}uint8_t read(int){return 0;}void write(int,uint8_t){}template<class T>void put(int,T&){}template<class T>void get(int,T&t){memset((void*)&t,0,sizeof t);}}; extern EE EEPROM;
struct NvsE{char k[12];uint16_t n;uint8_t d[260];}; extern NvsE gNvs[40];
struct Preferences{NvsE*f(const char*k,bool c=false){for(auto&e:gNvs){if(!strcmp(e.k,k))return &e;}if(c)for(auto&e:gNvs)if(!e.k[0]){strncpy(e.k,k,11);return &e;}return nullptr;}
 bool begin(const char*,bool){return true;}void put(const char*k,const void*p,size_t n){auto e=f(k,true);if(e&&n<=260){e->n=n;memcpy(e->d,p,n);}}
 size_t putBytes(const char*k,const void*p,size_t n){put(k,p,n);return n;}size_t getBytesLength(const char*k){auto e=f(k);return e?e->n:0;}size_t getBytes(const char*k,void*p,size_t n){auto e=f(k);if(!e)return 0;memcpy(p,e->d,std::min(n,(size_t)e->n));return e->n;}
 void putUChar(const char*k,uint8_t v){put(k,&v,1);}uint8_t getUChar(const char*k,uint8_t d=0){auto e=f(k);return e?e->d[0]:d;}
 void putUShort(const char*k,uint16_t v){put(k,&v,2);}uint16_t getUShort(const char*k,uint16_t d=0){auto e=f(k);uint16_t v=d;if(e)memcpy(&v,e->d,2);return v;}
 void putULong(const char*k,uint32_t v){put(k,&v,4);}uint32_t getULong(const char*k,uint32_t d=0){auto e=f(k);if(!e)return d;uint32_t v;memcpy(&v,e->d,4);return v;}
 void putShort(const char*k,int16_t v){put(k,&v,2);}int16_t getShort(const char*k,int16_t d=0){auto e=f(k);if(!e)return d;int16_t v;memcpy(&v,e->d,2);return v;}};
struct Esp{uint64_t getEfuseMac(){return 0xA1B2C3D4E5ULL;}void restart(){gRestart=1;}uint32_t getFreeHeap(){return 150000;}}; extern Esp ESP;
inline uint32_t esp_random(){static uint32_t s=2463534242u^(uint32_t)gNow;s^=s<<13;s^=s>>17;s^=s<<5;return s;}inline void esp_fill_random(void*p,size_t n){for(size_t i=0;i<n;i++)((uint8_t*)p)[i]=esp_random()>>7;}
// SHA-256 / HMAC
struct mbedtls_sha256_context{uint32_t h[8];uint8_t b[64];uint64_t n;};
void shaI(mbedtls_sha256_context*);void shaU(mbedtls_sha256_context*,const void*,size_t);void shaF(mbedtls_sha256_context*,uint8_t*);
inline void mbedtls_sha256_init(void*){}inline void mbedtls_sha256_free(void*){}inline void mbedtls_sha256_starts(mbedtls_sha256_context*c,int){shaI(c);}inline void mbedtls_sha256_update(mbedtls_sha256_context*c,const void*p,size_t n){shaU(c,p,n);}inline void mbedtls_sha256_finish(mbedtls_sha256_context*c,uint8_t*o){shaF(c,o);}
typedef int mbedtls_md_info_t;
#define MBEDTLS_MD_SHA256 0
inline const int*mbedtls_md_info_from_type(int){return nullptr;}
void mbedtls_md_hmac(const int*,const unsigned char*k,size_t kl,const unsigned char*m,size_t ml,uint8_t*o);
// ESP-IDF
typedef int esp_err_t;
#define ESP_OK 0
inline void _x(){}
enum esp_reset_reason_t{ESP_RST_UNKNOWN,ESP_RST_POWERON,ESP_RST_EXT,ESP_RST_SW,ESP_RST_PANIC,ESP_RST_INT_WDT,ESP_RST_TASK_WDT,ESP_RST_WDT,ESP_RST_DEEPSLEEP,ESP_RST_BROWNOUT,ESP_RST_SDIO,ESP_RST_USB};
inline esp_reset_reason_t esp_reset_reason(){return (esp_reset_reason_t)gReset;}
struct esp_task_wdt_config_t{int timeout_ms,idle_core_mask;bool trigger_panic;};inline int esp_task_wdt_reconfigure(void*){return 0;}inline int esp_task_wdt_init(void*){return 0;}inline int esp_task_wdt_status(void*){return 0;}inline int esp_task_wdt_add(void*){return 0;}inline void esp_task_wdt_reset(){}
struct esp_partition_t{};enum esp_ota_img_states_t{ESP_OTA_IMG_PENDING_VERIFY,ESP_OTA_IMG_VALID};inline const esp_partition_t*esp_ota_get_running_partition(){return nullptr;}inline int esp_ota_get_state_partition(const void*,esp_ota_img_states_t*){return 1;}inline void esp_ota_mark_app_valid_cancel_rollback(){}
// NimBLE + HP pemilik tiruan
#define BLE_HS_IO_NO_INPUT_OUTPUT 3
namespace NIMBLE_PROPERTY{enum{READ=1,READ_ENC=2,WRITE=4,WRITE_ENC=8,NOTIFY=16,WRITE_NR=32};}
struct NimBLEConnInfo{uint16_t h=1;uint16_t getConnHandle(){return h;}};struct NimBLEServer;struct NimBLECharacteristic;
struct NimBLEServerCallbacks{virtual ~NimBLEServerCallbacks(){}virtual void onConnect(NimBLEServer*,NimBLEConnInfo&){}virtual void onDisconnect(NimBLEServer*,NimBLEConnInfo&,int){}};
struct NimBLECharacteristicCallbacks{virtual ~NimBLECharacteristicCallbacks(){}virtual void onWrite(NimBLECharacteristic*,NimBLEConnInfo&){}};
struct NimBLECharacteristic{std::string v;NimBLECharacteristicCallbacks*cb=nullptr;void setCallbacks(NimBLECharacteristicCallbacks*c){cb=c;}std::string getValue(){return v;}void setValue(const uint8_t*p,size_t n){v.assign((const char*)p,n);}void setValue(const char*p){v=p;}bool notify();};
struct NimBLEService{NimBLECharacteristic*createCharacteristic(const char*,int);void start(){}};
struct NimBLEServer{NimBLEServerCallbacks*cb=nullptr;void setCallbacks(NimBLEServerCallbacks*c){cb=c;}NimBLEService*createService(const char*){static NimBLEService s;return &s;}void disconnect(uint16_t);};
struct NimBLEAdvertising{void addServiceUUID(const char*){}void setName(const char*){}bool isAdvertising(){return true;}void setMinInterval(int){}void setMaxInterval(int){}void start(){}void stop(){}};
struct NimBLEDevice{static void init(const char*){}static void setPower(int){}static void setMTU(int){}static void setSecurityIOCap(int){}static void setSecurityAuth(bool,bool,bool){}static NimBLEServer*createServer();static NimBLEAdvertising*getAdvertising(){static NimBLEAdvertising a;return &a;}static void startAdvertising(){}};
inline int ble_gap_conn_rssi(uint16_t,int8_t*r){*r=(int8_t)gRssi;return 0;}

#include "hw.h"
#include "core.inc"
#include "Sarama_SmartKey_ESP32C3.ino"
#define HMACFN computeHmacSha256HexUpperKey
#define STATE snprintf(gOut,sizeof gOut,"{\"t\":%lu,\"kontak\":%d,\"starter\":%d,\"standar\":%d,\"sein\":%d,\"sirine\":%d,\"aman\":%d,\"kontakFw\":%d,\"mesinFw\":%d,\"alarm\":%d,\"alasan\":\"%s\",\"begal\":%d,\"paired\":%d,\"link\":%d,\"authed\":%d,\"abSec\":%d,\"pin\":%d,\"pinEntry\":%d,\"pinIdx\":%d,\"pinFail\":%d,\"pinLock\":%ld,\"bengkel\":%d,\"kunciPunya\":%d,\"ble\":%d,\"src\":\"%s\",\"tamu\":%d,\"rfMin\":%d,\"pinjam\":%d,\"tamuJalan\":%d,\"rfnp\":%d,\"rfbb\":%d,\"roll\":%d,\"rollStep\":%d,\"senyap\":%d,\"rfOn\":%d,\"dekat\":%d,\"getar\":%d,\"panas\":%ld,\"potong\":%d,\"potongSisa\":%ld,\"tidur\":%d,\"asal\":%d,\"standarUji\":%d,\"nyala\":%d,\"ambang\":%d,\"kej\":\"%s\",\"kejNo\":%lu,\"ver\":\"%s\"}",gNow,gPin[PIN_RELAY_KONTAK],gPin[PIN_RELAY_STARTER],gPin[PIN_RELAY_STANDAR],gPin[PIN_RELAY_SEIN],gPin[PIN_RELAY_BEEP],cfg.modeAman,kontakOn,engineStartedInCycle||engineRunningDetectedByVolt,alarmTriggered,lastAlarmReason,theftLockPending,ownerPaired,gLink,bleClientAuthed,antiBegalKeySec,emergencyPinEnabled,emergPinEntryActive,emergPinDigitIdx,pinFailTotal,emergPinLockedUntilMs?(long)(emergPinLockedUntilMs-gNow):0L,bengkelModeActive,physicalKeyOwnsKontak,(int)bleRssiAvg,lastStateSource,accessPass.guestMin,accessPass.rfMin,loanMin,guestTrip,rfAllowNoPhone,rfBiasaTanpaHp,rollCount(),rollLearnStep,cfg.silentMode,cfg.remoteFisikOn,cfg.autoStartOn,cfg.vibrationSensorOn,warmupActive?(long)(warmupEndAtMs-gNow):0L,cutoffBegalSec,theftCutAtMs?(long)(theftCutAtMs-gNow):0L,sleepModeActive,asalKunci,standarUji,keylessStart,constrain((int)cfg.rssiThreshold-3,-84,-48),lastAutoEvent,(unsigned long)autoEventSeq,FIRMWARE_VERSION);

#define EXP(n) __attribute__((export_name(#n))) extern "C"
static char gOut[2048],gIn[256];
EXP(inbuf) char*inbuf(){return gIn;}
EXP(logbuf) char*logbuf(){return gLog;}
EXP(logclear) void logclear(){gLogN=0;gLog[0]=0;}
EXP(nvs) void*nvs(){return gNvs;} EXP(nvssize) int nvssize(){return sizeof gNvs;}
EXP(rtc) void*rtc(){return &tripRtc;} EXP(rtcsize) int rtcsize(){return sizeof tripRtc;}
EXP(boot) void boot(int reason,int latch){gReset=reason;gLatch=latch;setup();}
EXP(pin) void pin(int p,int v){gPin[p]=v;} EXP(adc) void adc(int p,int v){gAdc[p]=v;} EXP(volt) void volt(float v){gVolt=v;} EXP(rf) void rf(int c){gRf=c;}
EXP(fob) void fob(uint32_t hi,uint32_t lo,uint32_t serial,int cnt,int btn,int te,int low){fobSend((uint64_t)hi<<32|lo,serial,cnt,btn,te,low);}
EXP(kl) uint32_t kl(uint32_t d,uint32_t hi,uint32_t lo,int dec){uint64_t k=(uint64_t)hi<<32|lo;return dec?keeloqDecrypt(d,k):keeloqEncrypt(d,k);}
EXP(restart) int restart(){return gRestart;}
static void simResetSession(){gSimSessionKey[0]=0;gSimCmdSeq=0;}
static void simDeriveKey(const char*serial,const std::string&nonce){char msg[64]={0},hx[65]={0};snprintf(msg,sizeof msg,"sk:%s",nonce.c_str());for(size_t i=3;msg[i];i++)if(msg[i]>='A'&&msg[i]<='Z')msg[i]=(char)(msg[i]+32);HMACFN(serial,msg,hx);for(int i=0;i<30;i++){char c=hx[i];if(c>='a'&&c<='z')c=(char)(c-32);gSimSessionKey[i]=c;}gSimSessionKey[30]=0;gSimCmdSeq=0;}
static void simSignAndSend(const char*raw){std::string s(raw?raw:"");if(s.rfind("auth:",0)==0||s.rfind("auth2:",0)==0||s.rfind("bind:",0)==0||s.rfind("sig:",0)==0||s=="challenge"||s=="hello"||gSimSessionKey[0]==0){phoneWrite(s);return;}uint32_t seq=++gSimCmdSeq;char seqBuf[16];snprintf(seqBuf,sizeof seqBuf,"%lu",(unsigned long)seq);std::string macIn=std::string("cmd:")+seqBuf+":"+s;char hx[65]={0};HMACFN(gSimSessionKey,macIn.c_str(),hx);hx[32]=0;phoneWrite(std::string("sig:")+seqBuf+":"+hx+":"+s);}
EXP(phone) void phone(int on,int rssi,int key){gRssi=rssi;gKnowsKey=key;if(on&&!gLink&&gSrv.cb){gLink=true;gAuthReply.clear();simResetSession();gSrv.cb->onConnect(&gSrv,gCi);}else if(!on&&gLink){simResetSession();gSrv.disconnect(1);}}
EXP(wifi) void wifi(int on,int rssi){gWifi=on;gWifiRssi=rssi;wsClientSessionAuthed[0]=on!=0;wifiSessionVerified=on!=0;} // Hotspot HP pemilik: tersambung dan terverifikasi
EXP(wifiRaw) void wifiRaw(int on,int rssi){gWifi=on;gWifiRssi=rssi;wsClientSessionAuthed[0]=false;wifiSessionVerified=false;} // Hotspot tanpa verifikasi sesi HMAC
EXP(setBssid) void setBssid(int lastByte){WiFi.bssid[5]=(uint8_t)lastByte;}
EXP(gantiSerial) void gantiSerial(){copySafeCString(cfg.deviceSerial,sizeof(cfg.deviceSerial),gIn);saveConfig();accessPassSave();flushConfigNow();}
EXP(ujiPinFailCap) int ujiPinFailCap(){bool locked=false;for(int i=0;i<260;i++)locked=recordPinFailure(gNow);return locked?pinFailTotal:-1;}
EXP(cmd) void cmd(){simSignAndSend(gIn);}
EXP(cmdRaw) void cmdRaw(){phoneWrite(gIn);}
EXP(step) void step(int ms){for(int i=0;i<ms&&!gRestart;i+=10){gNow+=10;Ticker::poll();if(!gAuthReply.empty()){const char*k=gKnowsKey?cfg.deviceSerial:"SALAHKODE123";char hx[65];HMACFN(k,gAuthReply.c_str(),hx);std::string n=gAuthReply;gAuthReply.clear();phoneWrite(std::string("auth:")+hx);simDeriveKey(k,n);}loop();}}
EXP(aki) float aki(){return cachedBatteryVolts;} EXP(telemetri) const char*telemetri(){return gTel.c_str();}
EXP(hilang) void hilang(int n){gHilang=n;gHilangN=0;}
EXP(state) char*state(){STATE return gOut;}
EXP(outs) int outs(){return (gPin[PIN_RELAY_KONTAK]?1:0)|(gPin[PIN_RELAY_STARTER]?2:0)|(gPin[PIN_RELAY_STANDAR]?4:0)|(gPin[PIN_RELAY_SEIN]?8:0)|(gPin[PIN_RELAY_BEEP]?16:0);}

EXP(seed) void seed(){cfg.wifiProvisioned=true;strcpy(cfg.wifiSsid,"HP-SIMULASI");strcpy(cfg.wifiPass,"simulasi123");cfg.remoteFisikOn=true;cfg.rfAman=1111;cfg.rfNormal=2222;cfg.rfBeep=3333;cfg.rfStartStop=4444;saveConfig();flushConfigNow();aturRemoteBiasaTanpaHp(true);}
EXP(lupaIzin) void lupaIzin(){for(auto&e:gNvs)if(!strcmp(e.k,"rfb"))e.k[0]=0;} // Unit yang baru diperbarui dari firmware lama: catatan izin remote biasa belum ada

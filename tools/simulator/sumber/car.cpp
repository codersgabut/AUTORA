#define CARSIM
#include "hw.h"
#include "core.inc"
#include "Sarama_CarSmartKey_ESP32C3.ino"
#define HMACFN computeHmacSha256HexUpperKey
#define STATE snprintf(gOut,sizeof gOut,"{\"t\":%lu,\"rel\":%d,\"immo\":%d,\"aman\":%d,\"kontakFw\":%d,\"mesinFw\":%d,\"alarm\":%d,\"alasan\":\"%s\",\"begal\":%d,\"paired\":%d,\"link\":%d,\"authed\":%d,\"pin\":%d,\"pinEntry\":%d,\"pinIdx\":%d,\"pinFail\":%d,\"pinLock\":%ld,\"bengkel\":%d,\"terkunci\":%d,\"remote\":%d,\"start\":%d,\"ble\":%d,\"src\":\"%s\",\"ab\":%d,\"rs\":%d,\"tamu\":%d,\"rfMin\":%d,\"pinjam\":%d,\"tamuJalan\":%d,\"rfnp\":%d,\"rfbb\":%d,\"roll\":%d,\"rollStep\":%d,\"asli\":%d,\"acc\":%d,\"hazard\":%d,\"senyap\":%d,\"rfOn\":%d,\"dekat\":%d,\"remOn\":%d,\"tamper\":%d,\"panas\":%ld,\"potong\":%d,\"potongSisa\":%ld,\"tolak\":\"%s\",\"getar\":%d,\"remBunyi\":%d,\"kunciRem\":%d,\"bukaRT\":%d,\"accTahan\":%d,\"ambang\":%d,\"ver\":\"%s\"}",gNow,gLatch,gPin[PIN_IMMO_CUT],cfg.modeAman,kontakHidup,mesinHidup||engineDetectedByVolt,alarmPintuAktif,lastAlarmReason,(int)hijackStage,ownerPaired,gLink,bleClientAuthed,emergencyPinEnabled,emergPinEntryActive,emergPinDigitIdx,pinFailTotal,emergPinLockedUntilMs?(long)(emergPinLockedUntilMs-gNow):0L,bengkelModeActive,pintuTerkunci,(int)(remoteStartEndAtMs!=0),(int)startState,(int)bleRssiAvg,lastStateSource,antiBegalAktif,remoteStartAllowed,accessPass.guestMin,accessPass.rfMin,loanMin,guestTrip,rfAllowNoPhone,rfBiasaTanpaHp,rollCount(),rollLearnStep,originalKeyActive,acHidup,hazardAktif,cfg.modeSilent,cfg.remoteRFAktif,cfg.modeProximity,alarmRemAktif,ignTamperActive,(int)(remoteStartEndAtMs!=0)&&remoteStartEndAtMs?(long)(remoteStartEndAtMs-gNow):0L,cutoffBegalSec,cutoffBegalSec&&(hijackStage>=HIJACK_WARN&&hijackStage<=HIJACK_WAIT_BRAKE)?(long)(hijackStartedMs+HIJACK_WARN_MS+cutoffBegalSec*1000UL-gNow):0L,carStartRejectReason?carStartRejectReason:"",vibSensorOn,alarmRemBunyi,cfg.autoLockRem,bukaRemTanganAktif,accTahanAktif,(cfg.rssiBuka<-30&&cfg.rssiBuka>-92)?(int)cfg.rssiBuka-3:(int)BLE_PROXIMITY_UNLOCK_RSSI,FIRMWARE_VERSION);

#define EXP(n) __attribute__((export_name(#n))) extern "C"
static char gOut[2048],gIn[256];
EXP(inbuf) char*inbuf(){return gIn;}
EXP(logbuf) char*logbuf(){return gLog;}
EXP(logclear) void logclear(){gLogN=0;gLog[0]=0;}
EXP(nvs) void*nvs(){return gNvs;} EXP(nvssize) int nvssize(){return sizeof gNvs;}
EXP(rtc) void*rtc(){return &tripRtc;} EXP(rtcsize) int rtcsize(){return sizeof tripRtc;}
EXP(boot) void boot(int reason,int latch){gReset=reason;gLatch=latch;setup();}
EXP(pin) void pin(int p,int v){const bool beda=gPin[p]!=v;gPin[p]=v;if(beda&&p==PIN_VIB&&gIsrVib)gIsrVib();} EXP(adc) void adc(int p,int v){gAdc[p]=v;} EXP(volt) void volt(float v){gVolt=v;} EXP(rf) void rf(int c){gRf=c;}
EXP(fob) void fob(uint32_t hi,uint32_t lo,uint32_t serial,int cnt,int btn,int te,int low){fobSend((uint64_t)hi<<32|lo,serial,cnt,btn,te,low);}
EXP(kl) uint32_t kl(uint32_t d,uint32_t hi,uint32_t lo,int dec){uint64_t k=(uint64_t)hi<<32|lo;return dec?keeloqDecrypt(d,k):keeloqEncrypt(d,k);}
EXP(restart) int restart(){return gRestart;}
static void simResetSession(){gSimSessionKey[0]=0;gSimCmdSeq=0;}
static void simDeriveKey(const char*serial,const std::string&nonce){char msg[64]={0},hx[65]={0};snprintf(msg,sizeof msg,"sk:%s",nonce.c_str());for(size_t i=3;msg[i];i++)if(msg[i]>='A'&&msg[i]<='Z')msg[i]=(char)(msg[i]+32);HMACFN(serial,msg,hx);for(int i=0;i<30;i++){char c=hx[i];if(c>='a'&&c<='z')c=(char)(c-32);gSimSessionKey[i]=c;}gSimSessionKey[30]=0;gSimCmdSeq=0;}
static void simSignAndSend(const char*raw){std::string s(raw?raw:"");if(s.rfind("auth:",0)==0||s.rfind("auth2:",0)==0||s.rfind("bind:",0)==0||s.rfind("sig:",0)==0||s=="challenge"||s=="hello"||gSimSessionKey[0]==0){phoneWrite(s);return;}uint32_t seq=++gSimCmdSeq;char seqBuf[16];snprintf(seqBuf,sizeof seqBuf,"%lu",(unsigned long)seq);std::string macIn=std::string("cmd:")+seqBuf+":"+s;char hx[65]={0};HMACFN(gSimSessionKey,macIn.c_str(),hx);hx[32]=0;phoneWrite(std::string("sig:")+seqBuf+":"+hx+":"+s);}
EXP(phone) void phone(int on,int rssi,int key){gRssi=rssi;gKnowsKey=key;if(on&&!gLink&&gSrv.cb){gLink=true;gAuthReply.clear();simResetSession();gSrv.cb->onConnect(&gSrv,gCi);}else if(!on&&gLink){simResetSession();gSrv.disconnect(1);}}
EXP(wifi) void wifi(int on,int rssi){gWifi=on;gWifiRssi=rssi;wsClientAuthed[0]=on!=0;} // Hotspot HP pemilik: tersambung dan terverifikasi
EXP(cmd) void cmd(){simSignAndSend(gIn);}
EXP(cmdRaw) void cmdRaw(){phoneWrite(gIn);}
EXP(step) void step(int ms){for(int i=0;i<ms&&!gRestart;i+=10){gNow+=10;Ticker::poll();if(!gAuthReply.empty()){const char*k=gKnowsKey?cfg.deviceSerial:"SALAHKODE123";char hx[65];HMACFN(k,gAuthReply.c_str(),hx);std::string n=gAuthReply;gAuthReply.clear();phoneWrite(std::string("auth:")+hx);simDeriveKey(k,n);}loop();}}
EXP(aki) float aki(){return cachedBatteryVolts;} EXP(telemetri) const char*telemetri(){return gTel.c_str();}
EXP(hilang) void hilang(int n){gHilang=n;gHilangN=0;}
EXP(state) char*state(){STATE return gOut;}
EXP(outs) int outs(){return gLatch|(gPin[PIN_IMMO_CUT]?256:0);}

EXP(seed) void seed(){cfg.wifiProvisioned=true;strcpy(cfg.ssid,"HP-SIMULASI");strcpy(cfg.pass,"simulasi123");cfg.remoteRFAktif=true;cfg.rfKunci=1111;cfg.rfBuka=2222;cfg.rfMesin=4444;cfg.rfModeAman=3333;saveConfig();flushConfigNow();aturRemoteBiasaTanpaHp(true);}
EXP(lupaIzin) void lupaIzin(){for(auto&e:gNvs)if(!strcmp(e.k,"rfb"))e.k[0]=0;} // Unit yang baru diperbarui dari firmware lama: catatan izin remote biasa belum ada

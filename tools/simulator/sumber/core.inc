
unsigned long gNow=1;int gPin[64];int gAdc[64];float gVolt=12.6f;unsigned long gRf=0;int gRssi=-60;int gWifi=0;int gWifiRssi=-50;int gRestart=0;int gReset=1;uint8_t gShift=0,gLatch=0;
unsigned long gUs=0;void(*gIsr)()=nullptr;void(*gIsrVib)()=nullptr;
SerialT Serial;WiFiT WiFi;MDNST MDNS;Upd Update;EE EEPROM;Esp ESP;NvsE gNvs[40];
static char gLog[8192];static int gLogN=0;void logPut(const char*c){int n=strlen(c);if(gLogN+n<(int)sizeof gLog-1){memcpy(gLog+gLogN,c,n+1);gLogN+=n;}}
void digitalWrite(int p,int v){int was=gPin[p];gPin[p]=v;
#ifdef CARSIM
 if(p==8&&v&&!was)gShift=(uint8_t)((gShift<<1)|(gPin[2]?1:0)); if(p==7&&v&&!was)gLatch=gShift;
#endif
}
static const uint32_t K[64]={0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2};
static uint32_t rr(uint32_t x,int n){return x>>n|x<<(32-n);}
static void blk(uint32_t*h,const uint8_t*p){uint32_t w[64],s[8];for(int i=0;i<16;i++)w[i]=p[i*4]<<24|p[i*4+1]<<16|p[i*4+2]<<8|p[i*4+3];for(int i=16;i<64;i++)w[i]=w[i-16]+(rr(w[i-15],7)^rr(w[i-15],18)^w[i-15]>>3)+w[i-7]+(rr(w[i-2],17)^rr(w[i-2],19)^w[i-2]>>10);memcpy(s,h,32);
 for(int i=0;i<64;i++){uint32_t a=s[7]+(rr(s[4],6)^rr(s[4],11)^rr(s[4],25))+((s[4]&s[5])^(~s[4]&s[6]))+K[i]+w[i],b=(rr(s[0],2)^rr(s[0],13)^rr(s[0],22))+((s[0]&s[1])^(s[0]&s[2])^(s[1]&s[2]));for(int j=7;j;j--)s[j]=s[j-1];s[4]+=a;s[0]=a+b;}for(int i=0;i<8;i++)h[i]+=s[i];}
void shaI(mbedtls_sha256_context*c){static const uint32_t H[8]={0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19};memcpy(c->h,H,32);c->n=0;}
void shaU(mbedtls_sha256_context*c,const void*v,size_t n){auto p=(const uint8_t*)v;while(n--){c->b[c->n++%64]=*p++;if(c->n%64==0)blk(c->h,c->b);}}
void shaF(mbedtls_sha256_context*c,uint8_t*o){uint64_t bits=c->n*8;uint8_t x=0x80;shaU(c,&x,1);x=0;while(c->n%64!=56)shaU(c,&x,1);for(int i=7;i>=0;i--){x=bits>>(i*8);shaU(c,&x,1);}for(int i=0;i<32;i++)o[i]=c->h[i/4]>>(24-8*(i%4));}
void mbedtls_md_hmac(const int*,const unsigned char*k,size_t kl,const unsigned char*m,size_t ml,uint8_t*o){uint8_t a[64]={0},b[64];memcpy(a,k,kl>64?64:kl);for(int i=0;i<64;i++){b[i]=a[i]^0x5c;a[i]^=0x36;}mbedtls_sha256_context c;shaI(&c);shaU(&c,a,64);shaU(&c,m,ml);shaF(&c,o);uint8_t t[32];memcpy(t,o,32);shaI(&c);shaU(&c,b,64);shaU(&c,t,32);shaF(&c,o);}
// ---- HP pemilik: melakukan challenge-response HMAC sungguhan seperti aplikasi ----
static NimBLEServer gSrv;static NimBLECharacteristic gCmd,gSta;static int gChr=0;static NimBLEConnInfo gCi;static bool gLink=false;static bool gKnowsKey=true;
NimBLEServer*NimBLEDevice::createServer(){return &gSrv;}
NimBLECharacteristic*NimBLEService::createCharacteristic(const char*,int){return gChr++==0?&gCmd:&gSta;}
static void phoneWrite(const std::string&s){if(!gLink||!gCmd.cb)return;gCmd.v=s;gCmd.cb->onWrite(&gCmd,gCi);}
void NimBLEServer::disconnect(uint16_t){if(gLink){gLink=false;if(cb)cb->onDisconnect(this,gCi,0);}}
static std::string gAuthReply;
static char gSimSessionKey[31]={0};
static uint32_t gSimCmdSeq=0;
static std::string gTelBuf,gTel; // status terakhir yang utuh diterima HP
static int gHilang=0,gHilangN=0; // uji: potongan status ke-n hilang di udara
bool NimBLECharacteristic::notify(){if(gHilang&&++gHilangN%gHilang==0){gTelBuf.clear();return true;}if(v.rfind("{\"type\":\"status\"",0)==0)gTelBuf=v;else if(!gTelBuf.empty())gTelBuf+=v;if(!gTelBuf.empty()&&gTelBuf.back()=='}'){gTel=gTelBuf;gTelBuf.clear();}
 size_t p=v.find("\"nonce\":\"");if(p==std::string::npos)return true;gAuthReply=v.substr(p+9,32);return true;}

// ---- Remote HCS301 tiruan: enkripsi KeeLoq + pulsa asli yang masuk lewat interrupt firmware ----
static uint32_t klB(uint32_t x,int n){return x>>n&1;}
static uint32_t keeloqEncrypt(uint32_t d,uint64_t k){for(int r=0;r<528;r++){uint32_t i=klB(d,1)|klB(d,9)<<1|klB(d,20)<<2|klB(d,26)<<3|klB(d,31)<<4;d=(d>>1)|((klB(d,0)^klB(d,16)^(uint32_t)(k>>(r&63)&1)^(0x3A5C742Eu>>i&1))<<31);}return d;}
static void lvl(int v,int us){gPin[10]=v;if(gIsr)gIsr();gUs+=us;}
static void fobSend(uint64_t key,uint32_t serial,uint16_t cnt,int btn,int te,int low){uint32_t pt=(uint32_t)btn<<28|(serial&0x3ff)<<16|cnt,w[3]={keeloqEncrypt(pt,key),(uint32_t)btn<<28|(serial&0xfffffff),(uint32_t)(low?1:0)};
 gUs=0;lvl(0,20000);for(int i=0;i<23;i++){lvl(1,te);lvl(0,i<22?te:te*10);}for(int i=0;i<66;i++){int b=w[i>>5]>>(i&31)&1;lvl(1,b?te:2*te);lvl(0,(b?2*te:te)+(i==65?39*te:0));}gPin[10]=0;gUs=0;}

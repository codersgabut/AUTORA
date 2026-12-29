// Uji acak: status terakhir yang diterima aplikasi harus sama dengan kondisi nyata modul, siapa pun yang memberi perintah.
const fs=require('fs');const {Kendaraan}=require('../sim.js');
let acak=1;const R=n=>{acak=(acak*1103515245+12345)&0x7fffffff;return (acak>>8)%n;};
const COCOK={motor:{kontak:'kontakFw',engineOn:'mesinFw',modeAman:'aman',alert:'alarm',sein:'sein0',silent:'senyap',remot:'rfOn',autoStart:'dekat',vibrationSensor:'getar',bengkel:'bengkel',rfAllowNoPhone:'rfnp',rfBiasaBebas:'rfbb',emergPinSet:'pin',cutSec:'potong',antiBegalKeySec:'abSec',rollCount:'roll',rollLearn:'rollStep',loanMin:'pinjam',guestPinMin:'tamu',rfNoPhoneMin:'rfMin'},
 mobil:{kontak:'kontakFw',ac:'acc',mesin:'mesinFw',terkunci:'terkunci',mode_aman:'aman',alarm_pintu:'alarm',sein:'hazard',silent:'senyap',rf_aktif:'rfOn',proximity:'dekat',bengkel:'bengkel',hijack_stage:'begal',remote_start:'remote',immo_cut:'immo',anti_begal:'ab',remote_start_izin:'rs',cutSec:'potong',alarm_rem:'remOn',kunci_asli:'asli',ign_tamper:'tamper',rfAllowNoPhone:'rfnp',rfBiasaBebas:'rfbb',emergPinSet:'pin',rollCount:'roll',rollLearn:'rollStep',loanMin:'pinjam',guestPinMin:'tamu',rfNoPhoneMin:'rfMin'}};
const hilang=+process.argv[4]||0; // potongan Bluetooth ke-n sengaja dihilangkan
const jml=+process.argv[2]||400,kedalaman=+process.argv[3]||14;let total=0,beda={},contoh={};
for(const [j,f] of [['motor','motor.wasm'],['mobil','car.wasm']]){const mod=new WebAssembly.Module(fs.readFileSync(f));
 for(let k=0;k<jml;k++){acak=k*7919+3;const u=new Kendaraan(j,mod),jejak=[];if(hilang)u.x.hilang(hilang);
  const app=c=>()=>{jejak.push('app:'+c);u.perintah(c);};
  const rf=(kode,ms)=>()=>{jejak.push('rf'+kode+'/'+ms);u.rf=kode;u.jalanMs(ms);u.rf=0;};
  const fob=(b,ms)=>()=>{jejak.push('rolling'+b+'/'+ms);u.tekanFob(b);u.jalanMs(ms);u.fob=0;};
  const stang=n=>()=>{jejak.push('stang x'+n);for(let i=0;i<n;i++){u.starterBtn=1;u.tombol=1;u.jalanMs(140);u.starterBtn=0;u.tombol=0;u.jalanMs(180);}};
  const tahan=ms=>()=>{jejak.push('stang tahan '+ms);u.starterBtn=1;u.tombol=1;u.jalanMs(ms);u.starterBtn=0;u.tombol=0;};
  const set=(p,v)=>()=>{jejak.push(p+'='+v);u[p]=v;};
  const umum=[app('keamanan/aman'),app('keamanan/normal'),app('kontak/on'),app('kontak/off'),app('mesin/start'),app('mesin/stop'),app('mesin/pemanasan/60'),app('mesin/pemanasan/batal'),app('lampu/sein/on'),app('lampu/sein/off'),app('fitur/senyap/on'),app('fitur/senyap/off'),app('fitur/remote_rf/off'),app('fitur/remote_rf/on'),app('fitur/bengkel/on'),app('fitur/bengkel/off'),app('fitur/pinjam/6'),app('fitur/pinjam/0'),app('fitur/rf_tanpa_hp/on/6'),app('fitur/rf_tanpa_hp/off'),app('fitur/rf_biasa_tanpa_hp/off'),app('fitur/rf_biasa_tanpa_hp/on'),app('rflearn/6'),app('rfclear/2'),app('fitur/pin_tamu/set/4123/6'),app('fitur/pin_tamu/off'),app('fitur/cutoff_begal/60'),app('fitur/proximity/on'),app('fitur/proximity/off'),app('fitur/pin_darurat/off'),
   rf(1111,300),rf(1111,3200),rf(2222,300),rf(2222,3200),rf(3333,300),rf(4444,3000),rf(4444,3000),fob(1,300),fob(2,300),fob(3,300),fob(4,3000),fob(4,3000),stang(1),stang(3),stang(3),tahan(900),tahan(2500),tahan(5000),set('getar',1),set('getar',0)];
  const khusus=j==='motor'?[set('kunci',1),set('kunci',1),set('kunci',0),set('kunci',0),app('fitur/getar/off'),app('fitur/getar/on'),app('fitur/anti_begal_kunci/20'),app('pencarian/bunyi')]
   :[set('rem',1),set('rem',1),set('rem',0),set('pintu',1),set('pintu',0),set('remTangan',0),set('remTangan',1),set('asli',1),set('asli',0),app('ac/on'),app('ac/off'),app('pencarian/sirine/on'),app('pencarian/sirine/off'),app('bagasi/buka'),app('pintu/kunci'),app('pintu/buka'),app('fitur/remote_start/off'),app('fitur/remote_start/on'),app('fitur/alarm_rem/on'),app('fitur/anti_begal/off'),app('fitur/anti_begal/on')];
  const semua=[...umum,...khusus];
  for(let i=0;i<kedalaman;i++){semua[R(semua.length)]();const jeda=[200,700,1500,6000,20000,50000][R(6)];u.jalanMs(jeda);
   // beri waktu 1,2 dtk tanpa perubahan, lalu bandingkan
   const butuh=hilang?250:12; // saat ada potongan hilang, tunggu status berkala berikutnya
   let stabil=0,dulu='',s;for(let t=0;t<(hilang?600:40)&&stabil<butuh;t++){u.jalanMs(100);s={...u.baca()};s.sein0=undefined;const kini=JSON.stringify(Object.values(COCOK[j]).map(x=>s[x]));stabil=kini===dulu?stabil+1:0;dulu=kini;}
   if(stabil<butuh||!u.link||!s.authed)continue;const T=JSON.parse(u.teks(u.x.telemetri())||'{}');total++;
   for(const [a,b] of Object.entries(COCOK[j])){if(s[b]===undefined)continue;if(T[a]===undefined){beda[j+' (tidak dikirim) '+a]=(beda[j+' (tidak dikirim) '+a]||0)+1;continue;}if(/Min$/.test(a)&&Math.abs(+T[a]-s[b])<=1&&+T[a]>0===s[b]>0)continue; // sisa menit boleh tertinggal sampai status berkala berikutnya
    if(+T[a]!==+s[b]){const n=j+' '+a+': aplikasi='+(+T[a])+' nyata='+(+s[b]);beda[n]=(beda[n]||0)+1;if(!contoh[n])contoh[n]=jejak.slice(-5).join(' > ');}}}
  }}
console.log('perbandingan:',total);for(const [k,v] of Object.entries(beda).sort((a,b)=>b[1]-a[1]))console.log(String(v).padStart(6),k,contoh[k]?'  <= '+contoh[k]:'');
if(Object.keys(beda).length){console.log('GAGAL: status aplikasi dan kondisi nyata berbeda');process.exitCode=1;}else console.log('LULUS sinkron');

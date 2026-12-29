const fs=require('fs');const {Kendaraan,SKENARIO}=require('../sim.js');
for(const [j,f] of [['motor','motor.wasm'],['mobil','car.wasm']]){const mod=new WebAssembly.Module(fs.readFileSync(f));
 let u=new Kendaraan(j,mod);console.log(j,JSON.stringify(u.s));
 for(const s of SKENARIO[j]){if(process.argv[2]&&process.argv[2]!==s.id)continue;u=new Kendaraan(j,mod);const g=s.run(u);let r;while(!(r=g.next()).done)u.jalanMs(r.value);u.baca();u.ambilLog();if(!r.value)process.exitCode=1;console.log(r.value?'LULUS':'GAGAL',s.id,'mesin',u.mesin,JSON.stringify(u.s).slice(0,330));if(process.argv[2])for(const l of u.log)console.log((l[0]/1000).toFixed(1),l[2],l[1]);}}

'use strict';
'require view';
'require fs';
'require uci';
'require ui';
'require poll';

function stateInfo(state, handshake) {
 if (handshake > 0) return { text:'WireGuard работает', color:'#22c55e', glow:'rgba(34,197,94,.18)' };
 var states={
  starting:['Запуск WDTT…','#3b82f6'], connecting:['Подключение к TURN…','#3b82f6'],
  captcha_requested:['Требуется капча','#f59e0b'], captcha_passed:['Капча пройдена','#06b6d4'],
  wg_config_ready:['TURN подключён','#06b6d4'], wg_starting:['Запуск WireGuard…','#8b5cf6'],
  wg_up:['Ожидание WireGuard handshake…','#8b5cf6'], wg_error:['Ошибка WireGuard','#ef4444'],
  error:['Ошибка подключения','#ef4444'], stopped:['Остановлен','#64748b']
 };
 var v=states[(state||'').trim()]||states.stopped;
 return {text:v[0],color:v[1],glow:'rgba(59,130,246,.16)'};
}

function bytes(n) {
 n=Number(n)||0;
 var units=['Б','КБ','МБ','ГБ','ТБ'], i=0;
 while(n>=1024 && i<units.length-1){n/=1024;i++}
 return (i===0?Math.round(n):n.toFixed(n<10?2:1))+' '+units[i];
}
function duration(sec) {
 sec=Math.max(0,Math.floor(Number(sec)||0));
 if(sec<60)return sec+' сек';
 if(sec<3600)return Math.floor(sec/60)+' мин '+(sec%60)+' сек';
 return Math.floor(sec/3600)+' ч '+Math.floor((sec%3600)/60)+' мин';
}
function hashes() {
 return (uci.get('wdtt-client','main','hashes')||'').split(/[\s,;]+/).map(function(v){return v.trim()}).filter(Boolean);
}
function extractHashes(value) {
 var out=[];
 (value||'').split(/[\s,]+/).forEach(function(item){
  item=item.trim(); if(!item)return;
  var m=item.match(/(?:https?:\/\/)?(?:m\.)?vk\.(?:com|ru)\/call\/join\/([^?#/]+)/i), h=m?m[1]:item;
  try{h=decodeURIComponent(h)}catch(e){}
  if(!/^[A-Za-z0-9_-]{10,}$/.test(h))throw new Error('Не удалось получить хэш из: '+item);
  if(out.indexOf(h)<0)out.push(h);
 });
 if(!out.length)throw new Error('Вставьте хотя бы одну ссылку VK');
 return out;
}
function latestHandshake(text) {
 var latest=0;
 (text||'').split('\n').forEach(function(line){var f=line.trim().split(/\s+/), n=Number(f[f.length-1]);if(n>latest)latest=n});
 return latest;
}
function ledInfo(text) {
 var values={};
 (text||'').split('\n').forEach(function(line){var p=line.indexOf('=');if(p>0)values[line.slice(0,p)]=line.slice(p+1)});
 var modes={blue:['Синий · Proxy','#60a5fa'],blue_blink:['Синий мигает · запуск WDTT','#60a5fa'],purple:['Фиолетовый · WDTT + WireGuard','#c084fc'],red_blink:['Красный мигает · ошибка','#f87171'],red:['Красный · нет связи с модемом','#ef4444'],off:['Отключена','#64748b']};
 var v=modes[values.mode]||['Ожидание данных','#94a3b8'];
 return {text:v[0],color:v[1]};
}
function metric(label, value, sub, accent, id) {
 var valueAttrs={'class':'wdtt-metric-value','style':accent?'color:'+accent:''}, subAttrs={'class':'wdtt-metric-sub'};
 if(id){valueAttrs.id=id+'-value';subAttrs.id=id+'-sub'}
 return E('div',{'class':'wdtt-metric'},[
  E('div',{'class':'wdtt-metric-label'},label),
  E('div',valueAttrs,value),
  E('div',subAttrs,sub||'')
 ]);
}
return view.extend({
 load:function(){
  return uci.load('wdtt-client').then(function(){
   var iface=(uci.get('wdtt-client','main','wg_iface')||'wdtt-wg').replace(/-/g,'_');
   return Promise.all([
    fs.read('/tmp/run/wdtt-client/state').catch(function(){return 'stopped'}),
    fs.read('/tmp/run/wdtt-client/stats.json').catch(function(){return '{}'}),
    fs.exec('/usr/bin/wg',['show',iface,'latest-handshakes']).catch(function(){return {stdout:''}}),
    fs.exec('/usr/sbin/wdttctl',['autostart','status']).catch(function(){return {stdout:'0'}}),
    fs.read('/tmp/run/wdtt-client/led.state').catch(function(){return ''})
   ]);
  });
 },

 addHash:function(){
  var input=E('textarea',{'rows':5,'class':'cbi-input-textarea','style':'width:100%;font-family:monospace',
   'placeholder':'https://vk.com/call/join/…\nhttps://vk.com/call/join/…','spellcheck':'false'});
  ui.showModal('Добавить VK-ссылки',[
   E('p',{},'Вставьте одну или несколько ссылок. WDTT сохранит только хэши после /call/join/ и пропустит дубликаты.'),
   input,
   E('div',{'class':'right','style':'margin-top:1em'},[
    E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',
    E('button',{'class':'btn cbi-button-positive','click':ui.createHandlerFn(this,function(ev){
     var add;
     try{add=extractHashes(input.value)}catch(e){ui.addNotification(null,E('p',{},e.message),'error');return}
     var all=hashes(), before=all.length;
     add.forEach(function(h){if(all.indexOf(h)<0)all.push(h)});
     uci.set('wdtt-client','main','hashes',all.join(',')); ev.currentTarget.disabled=true;
     return uci.save().then(function(){return fs.exec('/usr/sbin/wdttctl',['restart'])}).then(function(){
      ui.hideModal(); ui.addNotification(null,E('p',{},'Добавлено: '+(all.length-before)+'. Всего хэшей: '+all.length+'. WDTT перезапущен.'),'info');
      window.setTimeout(function(){location.reload()},900);
     }).catch(function(e){ev.currentTarget.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')});
    })},'Добавить и применить')
   ])
  ]);
 },

 render:function(data){
  var self=this, state=(data[0]||'stopped').trim(), stats={};
  try{stats=JSON.parse(data[1]||'{}')}catch(e){}
  var hs=latestHandshake(data[2].stdout), isRunning=state!=='stopped', auto=(data[3].stdout||'').trim()==='1', led=ledInfo(data[4]);
  var configured=Number(uci.get('wdtt-client','main','workers')||18), allHashes=hashes();
  var used=Math.min(allHashes.length,Math.ceil(configured/9)), peer=uci.get('wdtt-client','main','peer')||'', server=peer||'Не настроен';
  var needsSetup=!peer || !(uci.get('wdtt-client','main','password')||'') || !allHashes.length;
  var autoText=E('strong',{},auto?'Включён':'Выключен'),autoInput=E('input',{'type':'checkbox'});
  autoInput.checked=auto;
  autoInput.addEventListener('change',function(ev){
   var el=ev.currentTarget,v=el.checked;el.disabled=true;autoText.textContent=v?'Включён':'Выключен';
   fs.exec('/usr/sbin/wdttctl',['autostart',v?'on':'off']).then(function(){
    ui.addNotification(null,E('p',{},v?'Автозапуск WDTT включён.':'Автозапуск WDTT выключен.'),'info');
   }).catch(function(e){el.checked=!v;autoText.textContent=!v?'Включён':'Выключен';ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){el.disabled=false});
  });
  var toggleButton=E('button',{'id':'wdtt-toggle','class':'btn cbi-button '+(isRunning?'cbi-button-negative':'cbi-button-positive')},isRunning?'Отключить':'Подключить');
  toggleButton.addEventListener('click',ui.createHandlerFn(this,function(ev){
   var button=ev.currentTarget;button.disabled=true;
   return fs.read('/tmp/run/wdtt-client/state').catch(function(){return 'stopped'}).then(function(current){
    return fs.exec('/usr/sbin/wdttctl',[(current||'stopped').trim()!=='stopped'?'stop':'start']);
   }).then(function(){window.setTimeout(function(){location.reload()},700)}).catch(function(e){button.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')});
  }));
  var root=E('div',{'class':'wdtt-page'},[
   E('style',{},'.wdtt-page{--card:rgba(24,32,46,.9);--line:rgba(148,163,184,.14);--muted:#94a3b8}.wdtt-hero{padding:24px;border-radius:18px;background:linear-gradient(135deg,#0f172a,#172554 58%,#164e63);color:#fff;box-shadow:0 14px 35px rgba(15,23,42,.22);margin-bottom:16px}.wdtt-hero-top{display:flex;align-items:center;justify-content:space-between;gap:16px;flex-wrap:wrap}.wdtt-title{font-size:27px;font-weight:750;letter-spacing:-.5px}.wdtt-sub{opacity:.7;margin-top:5px}.wdtt-badge{display:inline-flex;align-items:center;gap:8px;padding:8px 13px;border-radius:999px;background:rgba(255,255,255,.1);font-weight:650}.wdtt-dot{width:9px;height:9px;border-radius:50%;box-shadow:0 0 14px currentColor}.wdtt-actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:20px}.wdtt-actions .btn{border-radius:9px;padding:8px 14px}.wdtt-welcome{color:#f8fafc;background:linear-gradient(135deg,rgba(37,99,235,.18),rgba(8,145,178,.12));border:1px solid rgba(96,165,250,.28);border-radius:14px;padding:20px;margin-bottom:14px}.wdtt-welcome h3{margin:0 0 6px;font-size:19px}.wdtt-steps{display:grid;grid-template-columns:repeat(4,1fr);gap:9px;margin:15px 0}.wdtt-step{padding:10px;border-radius:9px;background:rgba(15,23,42,.42);color:#cbd5e1;font-size:12px}.wdtt-step b{display:block;color:#93c5fd;margin-bottom:3px}.wdtt-grid{display:grid;grid-template-columns:repeat(4,minmax(150px,1fr));gap:12px}.wdtt-metric,.wdtt-panel{color:#f8fafc;background:var(--card);border:1px solid var(--line);border-radius:14px;box-shadow:0 5px 18px rgba(0,0,0,.13)}.wdtt-metric{padding:17px}.wdtt-metric-label{color:var(--muted);font-size:12px;text-transform:uppercase;letter-spacing:.055em}.wdtt-metric-value{font-size:23px;font-weight:730;margin:7px 0 4px}.wdtt-metric-sub{color:var(--muted);font-size:12px;min-height:18px}.wdtt-panels{display:grid;grid-template-columns:1.35fr 1fr;gap:12px;margin-top:12px}.wdtt-panel{padding:18px}.wdtt-panel-head{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:14px}.wdtt-panel-title{font-size:17px;font-weight:700}.wdtt-row{display:flex;justify-content:space-between;gap:16px;padding:10px 0;border-bottom:1px solid var(--line)}.wdtt-row:last-child{border:0}.wdtt-row span:first-child{color:var(--muted)}.wdtt-hashes{display:flex;gap:7px;flex-wrap:wrap}.wdtt-chip{font-family:monospace;font-size:12px;padding:5px 8px;border-radius:7px;background:rgba(59,130,246,.14);color:#93c5fd}.wdtt-switch{display:flex;align-items:center;gap:9px;cursor:pointer}.wdtt-switch input{width:36px;height:19px}.wdtt-progress{height:7px;border-radius:8px;background:rgba(100,116,139,.2);overflow:hidden;margin-top:9px}.wdtt-progress i{display:block;height:100%;border-radius:inherit;background:linear-gradient(90deg,#3b82f6,#22c55e)}.wdtt-podkop{margin-top:14px;padding:22px;color:#f8fafc;border-radius:18px;background:linear-gradient(135deg,#24113f,#312e81 58%,#4338ca);border:1px solid rgba(196,181,253,.22);box-shadow:0 12px 28px rgba(49,46,129,.22)}.wdtt-podkop-top{display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap}.wdtt-podkop-title{font-size:21px;font-weight:750}.wdtt-podkop-sub{color:#c4b5fd;margin-top:4px}.wdtt-podkop-grid{display:grid;grid-template-columns:repeat(4,minmax(150px,1fr));gap:10px;margin-top:17px}.wdtt-podkop-item{padding:13px;border-radius:11px;background:rgba(15,23,42,.32);border:1px solid rgba(221,214,254,.12)}.wdtt-podkop-label{font-size:11px;text-transform:uppercase;letter-spacing:.06em;color:#c4b5fd;margin-bottom:7px}.wdtt-podkop-value{font-weight:700}.wdtt-podkop select{width:100%;color:#111827}.wdtt-podkop-note{margin-top:13px;padding:10px 12px;border-radius:10px;background:rgba(15,23,42,.28);color:#ddd6fe;font-size:12px}.wdtt-developer{text-align:center;color:var(--muted);font-size:12px;padding:18px 8px 4px}.wdtt-developer a{color:#93c5fd;text-decoration:none}@media(max-width:900px){.wdtt-grid{grid-template-columns:repeat(2,1fr)}.wdtt-panels{grid-template-columns:1fr}.wdtt-steps{grid-template-columns:repeat(2,1fr)}.wdtt-podkop-grid{grid-template-columns:repeat(2,1fr)}}@media(max-width:520px){.wdtt-grid,.wdtt-steps,.wdtt-podkop-grid{grid-template-columns:1fr}.wdtt-hero,.wdtt-podkop{padding:19px}}'),
   E('div',{'class':'wdtt-welcome','style':needsSetup?'':'display:none'},[
    E('h3',{},'Добро пожаловать в WDTT VPN'),
    E('div',{'style':'color:#cbd5e1'},'Для работы клиента импортируйте ссылку, созданную на вашем сервере WDTT.'),
    E('div',{'class':'wdtt-steps'},[
     E('div',{'class':'wdtt-step'},[E('b',{},'1. Сервер'),'Создайте клиентскую wdtt:// ссылку.']),
     E('div',{'class':'wdtt-step'},[E('b',{},'2. Импорт'),'Вставьте ссылку в LuCI.']),
     E('div',{'class':'wdtt-step'},[E('b',{},'3. Подключение'),'Запустите WDTT на главной.']),
     E('div',{'class':'wdtt-step'},[E('b',{},'4. Капча'),'Пройдите проверку VK, если она появится.'])
    ]),
    E('a',{'href':L.url('admin/services/wdtt/import'),'class':'btn cbi-button cbi-button-action'},'Перейти к импорту ссылки →')
   ]),
   E('div',{'class':'wdtt-hero'},[
    E('div',{'class':'wdtt-hero-top'},[
     E('div',{},[E('div',{'class':'wdtt-title'},'WDTT VPN'),E('div',{'class':'wdtt-sub'},server)]),
     E('div',{'class':'wdtt-badge'},[E('i',{'id':'wdtt-dot','class':'wdtt-dot'}),E('span',{'id':'wdtt-status'})])
    ]),
    E('div',{'class':'wdtt-actions'},[
     toggleButton,
     E('button',{'class':'btn cbi-button cbi-button-action','click':ui.createHandlerFn(this,function(ev){ev.currentTarget.disabled=true;return fs.exec('/usr/sbin/wdttctl',['restart']).then(function(){window.setTimeout(function(){location.reload()},900)})})},'↻ Перезапустить WDTT'),
     E('button',{'class':'btn','click':ui.createHandlerFn(this,this.addHash)},'+ Добавить ссылку VK')
    ])
   ]),
   E('div',{'class':'wdtt-grid'},[
    metric('TURN-воркеры',String(stats.workers||0)+' / '+configured,'активно / настроено',(stats.workers||0)>0?'#16a34a':'#ef4444','wdtt-workers'),
    metric('Трафик',bytes((stats.rx||0)+(stats.tx||0)),'↓ '+bytes(stats.rx)+'  ·  ↑ '+bytes(stats.tx),null,'wdtt-traffic'),
    metric('Задержка TURN',(stats.turn_rtt_ms?Number(stats.turn_rtt_ms).toFixed(0):'—')+' мс','до relay-сервера',null,'wdtt-rtt'),
    metric('WireGuard',hs?duration(Date.now()/1000-hs):'нет handshake',hs?'последний handshake':'соединение не подтверждено',hs?'#16a34a':'#f59e0b','wdtt-wg')
   ]),
   E('div',{'class':'wdtt-panels'},[
    E('div',{'class':'wdtt-panel'},[
     E('div',{'class':'wdtt-panel-head'},[E('div',{'class':'wdtt-panel-title'},'Состояние туннеля'),E('span',{'style':'color:var(--muted);font-size:12px'},'обновление каждые 3 сек')]),
     E('div',{'class':'wdtt-row'},[E('span',{},'DTLS handshake'),E('strong',{'id':'wdtt-dtls'},stats.dtls_ms?Number(stats.dtls_ms).toFixed(0)+' мс':'—')]),
     E('div',{'class':'wdtt-row'},[E('span',{},'RTP-маскировка'),E('strong',{},uci.get('wdtt-client','main','obfs')||'audio')]),
     E('div',{'class':'wdtt-row'},[E('span',{},'MTU WireGuard'),E('strong',{},uci.get('wdtt-client','main','mtu')||'1380')]),
     E('div',{'class':'wdtt-row'},[E('span',{},'Индикатор роутера'),E('strong',{'id':'wdtt-led','style':'color:'+led.color},led.text)]),
     E('div',{'class':'wdtt-row'},[E('span',{},'Автозапуск после перезагрузки'),E('label',{'class':'wdtt-switch'},[
      autoInput,autoText
     ])])
    ]),
    E('div',{'class':'wdtt-panel'},[
     E('div',{'class':'wdtt-panel-head'},[E('div',{'class':'wdtt-panel-title'},'VK-хэши'),E('button',{'class':'btn cbi-button cbi-button-add','click':ui.createHandlerFn(this,this.addHash)},'+')]),
     E('div',{'style':'font-size:23px;font-weight:730'},'Используется '+used+' из '+allHashes.length),
     E('div',{'class':'wdtt-progress'},E('i',{'style':'width:'+(allHashes.length?Math.min(100,used/allHashes.length*100):0)+'%'})),
     E('p',{'style':'color:var(--muted);font-size:12px'},configured+' воркеров · '+Math.ceil(configured/9)+' группы TURN'),
     E('div',{'class':'wdtt-hashes'},allHashes.length?allHashes.map(function(h,i){return E('span',{'class':'wdtt-chip','title':h},'#'+(i+1)+' '+h.slice(0,7)+'…')}):[E('span',{'style':'color:var(--muted)'},'Хэши ещё не добавлены')])
    ])
   ]),
   E('div',{'class':'wdtt-developer'},['WDTT LuCI v1.0-r17 · Разработчик: Jordan_Dias · ',E('a',{'href':'https://t.me/Jordan_Dias','target':'_blank','rel':'noreferrer'},'Telegram разработчика')])
  ]);

  function paint(s, st, stamp){var x=stateInfo(st,stamp);s.textContent=x.text;s.previousSibling.style.background=x.color;s.previousSibling.style.color=x.color}
  function paintLive(st,liveStats,stamp,ledRaw){
   var running=(st||'stopped').trim()!=='stopped',ls=running?(liveStats||{}):{},indicator=ledInfo(ledRaw),el;
   paint(root.querySelector('#wdtt-status'),st,stamp);
   toggleButton.textContent=running?'Отключить':'Подключить';
   toggleButton.className='btn cbi-button '+(running?'cbi-button-negative':'cbi-button-positive');
   el=root.querySelector('#wdtt-workers-value');el.textContent=String(ls.workers||0)+' / '+configured;el.style.color=(ls.workers||0)>0?'#16a34a':'#ef4444';
   root.querySelector('#wdtt-traffic-value').textContent=bytes((ls.rx||0)+(ls.tx||0));
   root.querySelector('#wdtt-traffic-sub').textContent='↓ '+bytes(ls.rx)+'  ·  ↑ '+bytes(ls.tx);
   root.querySelector('#wdtt-rtt-value').textContent=(ls.turn_rtt_ms?Number(ls.turn_rtt_ms).toFixed(0):'—')+' мс';
   el=root.querySelector('#wdtt-wg-value');el.textContent=stamp?duration(Date.now()/1000-stamp):'нет handshake';el.style.color=stamp?'#16a34a':'#f59e0b';
   root.querySelector('#wdtt-wg-sub').textContent=stamp?'последний handshake':'соединение не подтверждено';
   root.querySelector('#wdtt-dtls').textContent=ls.dtls_ms?Number(ls.dtls_ms).toFixed(0)+' мс':'—';
   el=root.querySelector('#wdtt-led');el.textContent=indicator.text;el.style.color=indicator.color;
  }
  paintLive(state,stats,hs,data[4]);
  poll.add(function(){
   var iface=(uci.get('wdtt-client','main','wg_iface')||'wdtt-wg').replace(/-/g,'_');
   return Promise.all([
    fs.read('/tmp/run/wdtt-client/state').catch(function(){return 'stopped'}),
    fs.read('/tmp/run/wdtt-client/stats.json').catch(function(){return '{}'}),
    fs.exec('/usr/bin/wg',['show',iface,'latest-handshakes']).catch(function(){return {stdout:''}}),
    fs.read('/tmp/run/wdtt-client/led.state').catch(function(){return ''})
   ]).then(function(r){var live={};try{live=JSON.parse(r[1]||'{}')}catch(e){}paintLive(r[0],live,latestHandshake(r[2].stdout),r[3])});
  },3);
  return root;
 },
 handleSave:null,handleSaveApply:null,handleReset:null
});

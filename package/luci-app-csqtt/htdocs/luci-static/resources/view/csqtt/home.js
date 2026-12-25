'use strict';
'require view';
'require fs';
'require uci';
'require ui';
'require poll';

function stateInfo(state, active) {
 if (active) return { text:'CSQTT работает', color:'#22c55e', glow:'rgba(34,197,94,.18)' };
 var states={
  starting:['Запуск CSQTT…','#3b82f6'], waiting_network:['Ожидание исходящего интерфейса…','#3b82f6'], connecting:['Подключение к TURN…','#3b82f6'],
  captcha_requested:['Требуется капча','#f59e0b'], captcha_passed:['Капча пройдена','#06b6d4'],
  tun_config_ready:['TURN подключён · настройка TUN','#06b6d4'], tunnel_up:['CSQTT TUN работает','#22c55e'],
  tun_error:['Ошибка TUN-интерфейса','#ef4444'], error:['Ошибка подключения','#ef4444'], stopped:['Остановлен','#64748b']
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
function handshakeTime(ms) {
 ms=Number(ms||0);
 if(!ms)return '—';
 return ms>=1000?(ms/1000).toFixed(1).replace('.',',')+' с':Math.round(ms)+' мс';
}
function hashes() {
 return (uci.get('csqtt-client','main','hashes')||'').split(/[\s,;]+/).map(function(v){return v.trim()}).filter(Boolean);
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
function ledInfo(text) {
 var values={};
 (text||'').split('\n').forEach(function(line){var p=line.indexOf('=');if(p>0)values[line.slice(0,p)]=line.slice(p+1)});
 var modes={blue:['Синий · Proxy','#60a5fa'],blue_blink:['Синий мигает · запуск CSQTT','#60a5fa'],purple:['Фиолетовый · CSQTT TUN','#c084fc'],red_blink:['Красный мигает · ошибка','#f87171'],red:['Красный · нет связи с модемом','#ef4444'],off:['Отключена','#64748b']};
 var v=modes[values.mode]||['Ожидание данных','#94a3b8'];
 if(values.reason==='no_packet_flow')v=['Модем обнаружен · нет ответа на проверку','#ef4444'];
 if(values.reason==='modem_missing')v=['Модем не обнаружен','#ef4444'];
 return {text:v[0],color:v[1]};
}
function metric(label, value, sub, accent, id) {
 var valueAttrs={'class':'csqtt-metric-value','style':accent?'color:'+accent:''}, subAttrs={'class':'csqtt-metric-sub'};
 if(id){valueAttrs.id=id+'-value';subAttrs.id=id+'-sub'}
 return E('div',{'class':'csqtt-metric'},[
  E('div',{'class':'csqtt-metric-label'},label),
  E('div',valueAttrs,value),
  E('div',subAttrs,sub||'')
 ]);
}
return view.extend({
 load:function(){
  return uci.load('csqtt-client').then(function(){
   var iface=(uci.get('csqtt-client','main','wg_iface')||'csqtt-tun').replace(/-/g,'_');
   return Promise.all([
    fs.read('/tmp/run/csqtt-client/state').catch(function(){return 'stopped'}),
    fs.read('/tmp/run/csqtt-client/stats.json').catch(function(){return '{}'}),
    fs.read('/tmp/run/csqtt-client/tunnel.started').catch(function(){return '0'}),
    Promise.resolve(uci.get('csqtt-client','main','autostart')==='1'),
    fs.read('/tmp/run/csqtt-client/led.state').catch(function(){return ''}),
    fs.read('/tmp/run/csqtt-client/error.json').catch(function(){return '{}'})
   ]);
  });
 },

 addHash:function(){
  var input=E('textarea',{'rows':5,'class':'cbi-input-textarea','style':'width:100%;font-family:monospace',
   'placeholder':'https://vk.com/call/join/…\nhttps://vk.com/call/join/…','spellcheck':'false'});
  ui.showModal('Добавить VK-ссылки',[
   E('p',{},'Вставьте одну или несколько ссылок. CSQTT сохранит только хэши после /call/join/ и пропустит дубликаты.'),
   input,
   E('div',{'class':'right','style':'margin-top:1em'},[
    E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',
    E('button',{'class':'btn cbi-button-positive','click':ui.createHandlerFn(this,function(ev){
     var add;
     try{add=extractHashes(input.value)}catch(e){ui.addNotification(null,E('p',{},e.message),'error');return}
     var all=hashes(), before=all.length;
     add.forEach(function(h){if(all.indexOf(h)<0)all.push(h)});
     uci.set('csqtt-client','main','hashes',all.join(',')); ev.currentTarget.disabled=true;
     return uci.save().then(function(){return fs.exec('/usr/sbin/csqttctl',['restart'])}).then(function(){
      ui.hideModal(); ui.addNotification(null,E('p',{},'Добавлено: '+(all.length-before)+'. Всего хэшей: '+all.length+'. CSQTT перезапущен.'),'info');
      window.setTimeout(function(){location.reload()},900);
     }).catch(function(e){ev.currentTarget.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')});
    })},'Добавить и применить')
   ])
  ]);
 },

 render:function(data){
  var self=this, state=(data[0]||'stopped').trim(), stats={};
  try{stats=JSON.parse(data[1]||'{}')}catch(e){}
  var started=Number((data[2]||'0').trim())||0, active=state==='tunnel_up'&&Number(stats.workers||0)>0, isRunning=state!=='stopped', auto=data[3]===true, led=ledInfo(data[4]);
  var configured=Number(uci.get('csqtt-client','main','workers')||18), allHashes=hashes();
  var used=Math.min(allHashes.length,Math.ceil(configured/9)), peer=uci.get('csqtt-client','main','peer')||'', server=peer||'Не настроен';
  var turnSource=uci.get('csqtt-client','main','turn_source')||'vk_teams', workspace=turnSource!=='vk_calls';
  var needsSetup=!peer || !(uci.get('csqtt-client','main','password')||'') || (!workspace && !allHashes.length);
  var autoText=E('strong',{},auto?'Включён':'Выключен'),autoInput=E('input',{'type':'checkbox'});
  autoInput.checked=auto;
  autoInput.addEventListener('change',function(ev){
   var el=ev.currentTarget,v=el.checked;el.disabled=true;autoText.textContent=v?'Включён':'Выключен';
   fs.exec('/usr/sbin/csqttctl',['autostart',v?'on':'off']).then(function(result){
    if(result.code!==0)throw new Error(result.stderr||'Не удалось сохранить автозапуск.');
    return fs.exec('/usr/sbin/csqttctl',['autostart','status']);
   }).then(function(result){
    if(result.code!==0||(result.stdout||'').trim()!==(v?'1':'0'))throw new Error(result.stderr||'Сохранение автозапуска не подтверждено.');
    uci.unload('csqtt-client');
    return uci.load('csqtt-client');
   }).then(function(){
    if((uci.get('csqtt-client','main','autostart')==='1')!==v)throw new Error('Настройка автозапуска не сохранилась.');
    ui.addNotification(null,E('p',{},v?'Автозапуск CSQTT включён.':'Автозапуск CSQTT выключен.'),'info');
   }).catch(function(e){el.checked=!v;autoText.textContent=!v?'Включён':'Выключен';ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){el.disabled=false});
  });
  var toggleButton=E('button',{'id':'csqtt-toggle','class':'btn cbi-button '+(isRunning?'cbi-button-negative':'cbi-button-positive')},isRunning?'Отключить':'Подключить');
  toggleButton.addEventListener('click',ui.createHandlerFn(this,function(ev){
   var button=ev.currentTarget;button.disabled=true;
   return fs.read('/tmp/run/csqtt-client/state').catch(function(){return 'stopped'}).then(function(current){
    return fs.exec('/usr/sbin/csqttctl',[(current||'stopped').trim()!=='stopped'?'stop':'start']);
   }).then(function(){window.setTimeout(function(){location.reload()},700)}).catch(function(e){button.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')});
  }));
  var actions=[toggleButton,E('button',{'class':'btn cbi-button cbi-button-action','click':ui.createHandlerFn(this,function(ev){ev.currentTarget.disabled=true;return fs.exec('/usr/sbin/csqttctl',['restart']).then(function(){window.setTimeout(function(){location.reload()},900)})})},'↻ Перезапустить CSQTT')];
  if(!workspace)actions.push(E('button',{'class':'btn','click':ui.createHandlerFn(this,this.addHash)},'+ Добавить ссылку VK'));
  var sourcePanel=workspace
   ? E('div',{'class':'csqtt-panel'},[
     E('div',{'class':'csqtt-panel-head'},[E('div',{'class':'csqtt-panel-title'},'Источник TURN'),E('span',{'style':'color:var(--muted);font-size:12px'},'VK Workspace')]),
     E('div',{'style':'font-size:23px;font-weight:730'},'VK Teams'),
     E('p',{'style':'color:var(--muted);font-size:12px'},'Гостевые TURN-креды выдаются автоматически. VK-аккаунт, VK-хеши и ручная ссылка на звонок не нужны.'),
     E('p',{'style':'color:var(--muted);font-size:12px'},'Комната VK Teams создаётся и переиспользуется клиентом автоматически.')
    ])
   : E('div',{'class':'csqtt-panel'},[
     E('div',{'class':'csqtt-panel-head'},[E('div',{'class':'csqtt-panel-title'},'VK-хэши'),E('button',{'class':'btn cbi-button cbi-button-add','click':ui.createHandlerFn(this,this.addHash)},'+')]),
     E('div',{'style':'font-size:23px;font-weight:730'},'Используется '+used+' из '+allHashes.length),
     E('div',{'class':'csqtt-progress'},E('i',{'style':'width:'+(allHashes.length?Math.min(100,used/allHashes.length*100):0)+'%'})),
     E('p',{'style':'color:var(--muted);font-size:12px'},configured+' воркеров · '+Math.ceil(configured/9)+' группы TURN'),
     E('div',{'class':'csqtt-hashes'},allHashes.length?allHashes.map(function(h,i){return E('span',{'class':'csqtt-chip','title':h},'#'+(i+1)+' '+h.slice(0,7)+'…')}):[E('span',{'style':'color:var(--muted)'},'Хэши ещё не добавлены')])
    ]);
  var root=E('div',{'class':'csqtt-page'},[
   E('style',{},'.csqtt-page{--card:rgba(24,32,46,.9);--line:rgba(148,163,184,.14);--muted:#94a3b8}.csqtt-hero{padding:24px;border-radius:18px;background:linear-gradient(135deg,#0f172a,#172554 58%,#164e63);color:#fff;box-shadow:0 14px 35px rgba(15,23,42,.22);margin-bottom:16px}.csqtt-hero-top{display:flex;align-items:center;justify-content:space-between;gap:16px;flex-wrap:wrap}.csqtt-title{font-size:27px;font-weight:750;letter-spacing:-.5px}.csqtt-sub{opacity:.7;margin-top:5px}.csqtt-badge{display:inline-flex;align-items:center;gap:8px;padding:8px 13px;border-radius:999px;background:rgba(255,255,255,.1);font-weight:650}.csqtt-dot{width:9px;height:9px;border-radius:50%;box-shadow:0 0 14px currentColor}.csqtt-actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:20px}.csqtt-actions .btn{border-radius:9px;padding:8px 14px}.csqtt-welcome{color:#f8fafc;background:linear-gradient(135deg,rgba(37,99,235,.18),rgba(8,145,178,.12));border:1px solid rgba(96,165,250,.28);border-radius:14px;padding:20px;margin-bottom:14px}.csqtt-welcome h3{margin:0 0 6px;font-size:19px}.csqtt-steps{display:grid;grid-template-columns:repeat(4,1fr);gap:9px;margin:15px 0}.csqtt-step{padding:10px;border-radius:9px;background:rgba(15,23,42,.42);color:#cbd5e1;font-size:12px}.csqtt-step b{display:block;color:#93c5fd;margin-bottom:3px}.csqtt-grid{display:grid;grid-template-columns:repeat(4,minmax(150px,1fr));gap:12px}.csqtt-metric,.csqtt-panel{color:#f8fafc;background:var(--card);border:1px solid var(--line);border-radius:14px;box-shadow:0 5px 18px rgba(0,0,0,.13)}.csqtt-metric{padding:17px}.csqtt-metric-label{color:var(--muted);font-size:12px;text-transform:uppercase;letter-spacing:.055em}.csqtt-metric-value{font-size:23px;font-weight:730;margin:7px 0 4px}.csqtt-metric-sub{color:var(--muted);font-size:12px;min-height:18px}.csqtt-panels{display:grid;grid-template-columns:1.35fr 1fr;gap:12px;margin-top:12px}.csqtt-panel{padding:18px}.csqtt-panel-head{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-bottom:14px}.csqtt-panel-title{font-size:17px;font-weight:700}.csqtt-row{display:flex;justify-content:space-between;gap:16px;padding:10px 0;border-bottom:1px solid var(--line)}.csqtt-row:last-child{border:0}.csqtt-row span:first-child{color:var(--muted)}.csqtt-hashes{display:flex;gap:7px;flex-wrap:wrap}.csqtt-chip{font-family:monospace;font-size:12px;padding:5px 8px;border-radius:7px;background:rgba(59,130,246,.14);color:#93c5fd}.csqtt-switch{display:flex;align-items:center;gap:9px;cursor:pointer}.csqtt-switch input{width:36px;height:19px}.csqtt-progress{height:7px;border-radius:8px;background:rgba(100,116,139,.2);overflow:hidden;margin-top:9px}.csqtt-progress i{display:block;height:100%;border-radius:inherit;background:linear-gradient(90deg,#3b82f6,#22c55e)}.csqtt-podkop{margin-top:14px;padding:22px;color:#f8fafc;border-radius:18px;background:linear-gradient(135deg,#24113f,#312e81 58%,#4338ca);border:1px solid rgba(196,181,253,.22);box-shadow:0 12px 28px rgba(49,46,129,.22)}.csqtt-podkop-top{display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap}.csqtt-podkop-title{font-size:21px;font-weight:750}.csqtt-podkop-sub{color:#c4b5fd;margin-top:4px}.csqtt-podkop-grid{display:grid;grid-template-columns:repeat(4,minmax(150px,1fr));gap:10px;margin-top:17px}.csqtt-podkop-item{padding:13px;border-radius:11px;background:rgba(15,23,42,.32);border:1px solid rgba(221,214,254,.12)}.csqtt-podkop-label{font-size:11px;text-transform:uppercase;letter-spacing:.06em;color:#c4b5fd;margin-bottom:7px}.csqtt-podkop-value{font-weight:700}.csqtt-podkop select{width:100%;color:#111827}.csqtt-podkop-note{margin-top:13px;padding:10px 12px;border-radius:10px;background:rgba(15,23,42,.28);color:#ddd6fe;font-size:12px}.csqtt-developer{text-align:center;color:var(--muted);font-size:12px;padding:18px 8px 4px}.csqtt-developer a{color:#93c5fd;text-decoration:none}@media(max-width:900px){.csqtt-grid{grid-template-columns:repeat(2,1fr)}.csqtt-panels{grid-template-columns:1fr}.csqtt-steps{grid-template-columns:repeat(2,1fr)}.csqtt-podkop-grid{grid-template-columns:repeat(2,1fr)}}@media(max-width:520px){.csqtt-grid,.csqtt-steps,.csqtt-podkop-grid{grid-template-columns:1fr}.csqtt-hero,.csqtt-podkop{padding:19px}}'),
   E('div',{'class':'csqtt-welcome','style':needsSetup?'':'display:none'},[
    E('h3',{},'Добро пожаловать в CSQTT'),
    E('div',{'style':'color:#cbd5e1'},'Для работы клиента импортируйте ссылку csqtt://, созданную на вашем сервере CSQTT.'),
    E('div',{'class':'csqtt-steps'},[
     E('div',{'class':'csqtt-step'},[E('b',{},'1. Сервер'),'Создайте клиентскую csqtt:// ссылку.']),
     E('div',{'class':'csqtt-step'},[E('b',{},'2. Импорт'),'Вставьте ссылку в LuCI.']),
     E('div',{'class':'csqtt-step'},[E('b',{},'3. Подключение'),'Запустите CSQTT на главной.']),
     E('div',{'class':'csqtt-step'},[E('b',{},'4. Капча'),'Пройдите проверку VK, если она появится.'])
    ]),
    E('a',{'href':L.url('admin/services/csqtt/import'),'class':'btn cbi-button cbi-button-action'},'Перейти к импорту ссылки →')
   ]),
   E('div',{'class':'csqtt-hero'},[
    E('div',{'class':'csqtt-hero-top'},[
     E('div',{},[E('div',{'class':'csqtt-title'},'CSQTT VPN'),E('div',{'class':'csqtt-sub'},server)]),
     E('div',{'class':'csqtt-badge'},[E('i',{'id':'csqtt-dot','class':'csqtt-dot'}),E('span',{'id':'csqtt-status'})])
    ]),
    E('div',{'class':'csqtt-actions'},[
     ...actions
    ])
   ]),
   E('div',{'class':'csqtt-grid'},[
    metric('TURN-воркеры',String(stats.workers||0)+' / '+configured,'активно / настроено',(stats.workers||0)>0?'#16a34a':'#ef4444','csqtt-workers'),
    metric('Трафик',bytes((stats.rx||0)+(stats.tx||0)),'↓ '+bytes(stats.rx)+'  ·  ↑ '+bytes(stats.tx),null,'csqtt-traffic'),
    metric('Задержка TURN',(stats.turn_rtt_ms?Number(stats.turn_rtt_ms).toFixed(0):'—')+' мс','до relay-сервера',null,'csqtt-rtt'),
    metric('CSQTT TUN',active?(started?duration(Date.now()/1000-started):'работает'):'не подключён',active?'туннель активен':'ожидание подключения',active?'#16a34a':'#f59e0b','csqtt-tun')
   ]),
   E('div',{'class':'csqtt-panels'},[
    E('div',{'class':'csqtt-panel'},[
     E('div',{'class':'csqtt-panel-head'},[E('div',{'class':'csqtt-panel-title'},'Состояние туннеля'),E('span',{'style':'color:var(--muted);font-size:12px'},'обновление каждые 3 сек')]),
     E('div',{'class':'csqtt-row'},[E('span',{},'Подключение CSQTT'),E('strong',{'id':'csqtt-handshake'},handshakeTime(stats.handshake_ms))]),
     E('div',{'class':'csqtt-row'},[E('span',{},'RTP-маскировка'),E('strong',{},uci.get('csqtt-client','main','obfs')||'audio')]),
     E('div',{'class':'csqtt-row'},[E('span',{},'MTU TUN'),E('strong',{},uci.get('csqtt-client','main','mtu')||'1380')]),
     E('div',{'class':'csqtt-row'},[E('span',{},'Индикатор роутера'),E('strong',{'id':'csqtt-led','style':'color:'+led.color},led.text)]),
     E('div',{'class':'csqtt-row'},[E('span',{},'Автозапуск после перезагрузки'),E('label',{'class':'csqtt-switch'},[
      autoInput,autoText
     ])])
    ]),
    sourcePanel
   ]),
   E('div',{'class':'csqtt-developer'},['CSQTT LuCI v2.5.3 · Разработчик: Jordan_Dias · ',E('a',{'href':'https://t.me/Jordan_Dias','target':'_blank','rel':'noreferrer'},'Telegram разработчика')])
  ]);

  function paint(s, st, stamp){var x=stateInfo(st,stamp);s.textContent=x.text;s.previousSibling.style.background=x.color;s.previousSibling.style.color=x.color}
  function paintLive(st,liveStats,startedAt,ledRaw){
   var running=(st||'stopped').trim()!=='stopped',ls=running?(liveStats||{}):{},indicator=ledInfo(ledRaw),el;
   var tunnel=(st||'').trim()==='tunnel_up'&&Number(ls.workers||0)>0;
   paint(root.querySelector('#csqtt-status'),st,tunnel);
   toggleButton.textContent=running?'Отключить':'Подключить';
   toggleButton.className='btn cbi-button '+(running?'cbi-button-negative':'cbi-button-positive');
   el=root.querySelector('#csqtt-workers-value');el.textContent=String(ls.workers||0)+' / '+configured;el.style.color=(ls.workers||0)>0?'#16a34a':'#ef4444';
   root.querySelector('#csqtt-traffic-value').textContent=bytes((ls.rx||0)+(ls.tx||0));
   root.querySelector('#csqtt-traffic-sub').textContent='↓ '+bytes(ls.rx)+'  ·  ↑ '+bytes(ls.tx);
   root.querySelector('#csqtt-rtt-value').textContent=(ls.turn_rtt_ms?Number(ls.turn_rtt_ms).toFixed(0):'—')+' мс';
   el=root.querySelector('#csqtt-tun-value');el.textContent=tunnel?(startedAt?duration(Date.now()/1000-startedAt):'работает'):'не подключён';el.style.color=tunnel?'#16a34a':'#f59e0b';
   root.querySelector('#csqtt-tun-sub').textContent=tunnel?'туннель активен':'ожидание подключения';
   root.querySelector('#csqtt-handshake').textContent=handshakeTime(ls.handshake_ms);
   el=root.querySelector('#csqtt-led');el.textContent=indicator.text;el.style.color=indicator.color;
  }
  var errorBox=E('div',{'class':'alert-message warning','style':'display:none'});
  root.prepend(errorBox);
  function paintError(raw){
   var detail={};try{detail=JSON.parse(raw||'{}')}catch(e){}
   var descriptions={protocol_mismatch:'Версии протокола клиента и сервера несовместимы. Проверьте версию ядра CSQTT 2.5.3 и сервера.',authentication:'Сервер отклонил авторизацию. Проверьте пароль и привязку клиента в панели сервера.'};
   errorBox.textContent=descriptions[detail.code]||detail.message||'';
   errorBox.style.display=errorBox.textContent?'':'none';
  }
  paintLive(state,stats,started,data[4]);
  paintError(data[5]);
  poll.add(function(){
   var iface=(uci.get('csqtt-client','main','wg_iface')||'csqtt-tun').replace(/-/g,'_');
   return Promise.all([
    fs.read('/tmp/run/csqtt-client/state').catch(function(){return 'stopped'}),
    fs.read('/tmp/run/csqtt-client/stats.json').catch(function(){return '{}'}),
    fs.read('/tmp/run/csqtt-client/tunnel.started').catch(function(){return '0'}),
    fs.read('/tmp/run/csqtt-client/led.state').catch(function(){return ''}),
    fs.read('/tmp/run/csqtt-client/error.json').catch(function(){return '{}'})
   ]).then(function(r){var live={};try{live=JSON.parse(r[1]||'{}')}catch(e){}paintLive(r[0],live,Number((r[2]||'0').trim())||0,r[3]);paintError(r[4])});
  },3);
  return root;
 },
 handleSave:null,handleSaveApply:null,handleReset:null
});

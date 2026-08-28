'use strict';
'require view';
'require fs';
'require poll';
'require uci';
'require ui';
'require wdtt.theme18 as theme';

function parseState(raw) {
 var state={mode:'unknown',reason:'unavailable',modem:'0',internet:'0',wdtt_state:'stopped',wg_handshake:'0',updated:'0'};
 (raw||'').split('\n').forEach(function(line){var p=line.indexOf('=');if(p>0)state[line.slice(0,p)]=line.slice(p+1).trim()});
 return state;
}
function info(mode) {
 var values={
  blue:{title:'Интернет работает',subtitle:'Podkop работает в режиме Proxy',color:'#3b82f6',rgb:'59,130,246'},
  blue_blink:{title:'WDTT запускается',subtitle:'Подключение к TURN или ожидание WireGuard',color:'#60a5fa',rgb:'96,165,250',blink:true},
  purple:{title:'WDTT и WireGuard работают',subtitle:'Туннель активен, WireGuard handshake получен',color:'#c084fc',rgb:'192,132,252'},
  red_blink:{title:'Ошибка подключения',subtitle:'Ошибка WDTT или выполняется восстановление модема',color:'#f87171',rgb:'248,113,113',blink:true},
  red:{title:'Нет связи через модем',subtitle:'Модем не обнаружен или пакеты не проходят',color:'#ef4444',rgb:'239,68,68'},
  off:{title:'Индикация выключена',subtitle:'Управление LED отключено в настройках WDTT',color:'#64748b',rgb:'100,116,139'}
 };
 return values[mode]||{title:'Ожидание данных',subtitle:'Служба индикации ещё не сообщила состояние',color:'#94a3b8',rgb:'148,163,184'};
}
function yes(value, good, bad){return value==='1'?E('span',{'style':'color:#22c55e;font-weight:700'},good):E('span',{'style':'color:#ef4444;font-weight:700'},bad)}

return view.extend({
 load:function(){return Promise.all([uci.load('wdtt-client'),fs.read('/tmp/run/wdtt-client/led.state').catch(function(){return ''})])},
 render:function(data){
  var raw=data[1],enabled=uci.get('wdtt-client','main','led_enabled')!=='0';
  var state=parseState(raw), current=info(state.mode);
  var toggle=E('button',{'class':'btn cbi-button '+(enabled?'cbi-button-negative':'cbi-button-positive')},enabled?'Отключить индикацию':'Включить индикацию');
  var root=E('div',{'class':'wdtt-ui router-led-page'},[
   theme.style(),
   E('style',{},'@keyframes routerLedPulse{0%,100%{opacity:1;box-shadow:0 0 14px currentColor,0 0 34px currentColor}50%{opacity:.28;box-shadow:0 0 5px currentColor}}.router-led-hero{padding:26px;border-radius:20px;color:#fff;margin-bottom:14px;border:1px solid rgba(255,255,255,.12);overflow:hidden;position:relative}.router-led-current{display:flex;align-items:center;gap:18px}.router-led-lamp{width:54px;height:54px;border-radius:50%;background:currentColor;box-shadow:0 0 14px currentColor,0 0 34px currentColor;flex:0 0 auto}.router-led-lamp.blink{animation:routerLedPulse 1s infinite!important}.router-led-title{font-size:24px;font-weight:760}.router-led-sub{color:#cbd5e1;margin-top:5px}.router-led-live{font-size:11px;text-transform:uppercase;letter-spacing:.08em;color:#94a3b8;margin-bottom:9px}.router-led-legend{display:grid;grid-template-columns:repeat(5,minmax(135px,1fr));gap:10px;margin-top:14px}.router-led-item{padding:15px;border-radius:14px;background:rgba(15,23,42,.72);border:1px solid rgba(148,163,184,.14);color:#f8fafc}.router-led-mini{width:16px;height:16px;border-radius:50%;background:currentColor;box-shadow:0 0 12px currentColor;margin-bottom:12px}.router-led-mini.blink{animation:routerLedPulse 1s infinite!important}.router-led-item b{display:block;margin-bottom:5px}.router-led-item span{display:block;color:#94a3b8;font-size:12px;line-height:1.4}@media(max-width:1000px){.router-led-legend{grid-template-columns:repeat(2,1fr)}}@media(max-width:520px){.router-led-legend{grid-template-columns:1fr}.router-led-current{align-items:flex-start}.router-led-title{font-size:21px}}'),
   theme.hero('Индикация роутера','Состояние штатного двухцветного LED на Huasifei WH3000 Pro. Данные обновляются каждые 3 секунды.','●'),
   E('div',{'style':'display:flex;justify-content:flex-end;margin:-4px 0 14px'},toggle),
   E('div',{'id':'router-led-hero','class':'router-led-hero'},E('div',{'class':'router-led-current'},[
    E('div',{'id':'router-led-lamp','class':'router-led-lamp'}),
    E('div',{},[E('div',{'class':'router-led-live'},'Текущий статус'),E('div',{'id':'router-led-title','class':'router-led-title'}),E('div',{'id':'router-led-sub','class':'router-led-sub'})])
   ])),
   E('div',{'class':'wdtt-grid-3'},[
    theme.card('Модем','Обнаружение устройства',E('div',{'id':'router-led-modem','class':'wdtt-big'})),
    theme.card('Передача пакетов','Проверка через интерфейс модема',E('div',{'id':'router-led-internet','class':'wdtt-big'})),
    theme.card('Туннель','WDTT · WireGuard',E('div',{'id':'router-led-tunnel','class':'wdtt-big'}))
   ]),
   E('div',{'class':'wdtt-card','style':'margin-top:14px'},[
    E('div',{'class':'wdtt-card-title'},'Что означают цвета'),
    E('div',{'class':'wdtt-card-sub'},'Фиолетовый цвет получается одновременным включением красного и синего каналов.'),
    E('div',{'class':'router-led-legend'},[
     ['blue','Синий горит','Интернет есть, Podkop работает в режиме Proxy'],
     ['blue_blink','Синий мигает','WDTT запускается или ожидает WireGuard'],
     ['purple','Фиолетовый','WDTT и WireGuard работают'],
     ['red_blink','Красный мигает','Ошибка подключения или восстановление модема'],
     ['red','Красный горит','Модем не обнаружен или пакеты не проходят']
    ].map(function(item){var x=info(item[0]);return E('div',{'class':'router-led-item'},[E('div',{'class':'router-led-mini'+(x.blink?' blink':''),'style':'color:'+x.color}),E('b',{},item[1]),E('span',{},item[2])])}))
   ]),
   E('div',{'class':'wdtt-note','style':'margin-top:14px'},[
    'Настроить индикацию и физическую кнопку можно в ',E('a',{'href':L.url('admin/services/wdtt/settings')},'Службы → WDTT VPN → Настройки'),'. DNS роутера не изменяется.'
   ]),
   theme.footer()
  ]);
  toggle.addEventListener('click',ui.createHandlerFn(this,function(){var next=!enabled;toggle.disabled=true;return fs.exec('/usr/sbin/wdttctl',['led',next?'on':'off']).then(function(r){if(r.code)throw new Error((r.stderr||'Не удалось изменить индикацию').trim());enabled=next;toggle.disabled=false;toggle.textContent=enabled?'Отключить индикацию':'Включить индикацию';toggle.className='btn cbi-button '+(enabled?'cbi-button-negative':'cbi-button-positive');ui.addNotification(null,E('p',{},enabled?'Индикация включена.':'Индикация отключена.'),'info')}).catch(function(e){toggle.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')})}));
  function paint(value){
   if(!enabled)value.mode='off';
   var x=info(value.mode),hero=root.querySelector('#router-led-hero'),lamp=root.querySelector('#router-led-lamp');
   hero.style.background='linear-gradient(135deg,rgba('+x.rgb+',.28),#0f172a 62%,#111827)';
   lamp.style.color=x.color; lamp.className='router-led-lamp'+(x.blink?' blink':'');
   root.querySelector('#router-led-title').textContent=x.title; root.querySelector('#router-led-sub').textContent=x.subtitle;
   if(!enabled){
    var paused=function(){return E('span',{'style':'color:#94a3b8;font-weight:700'},'Не отслеживается')};
    root.querySelector('#router-led-modem').replaceChildren(paused());
    root.querySelector('#router-led-internet').replaceChildren(paused());
    root.querySelector('#router-led-tunnel').textContent='Индикация выключена';
    return;
   }
   root.querySelector('#router-led-modem').replaceChildren(yes(value.modem,'Обнаружен','Не обнаружен'));
   root.querySelector('#router-led-internet').replaceChildren(yes(value.internet,'Пакеты проходят','Нет ответа'));
   root.querySelector('#router-led-tunnel').textContent=value.wg_handshake==='1'?'WDTT + WG':(value.wdtt_state==='stopped'?'Proxy':value.wdtt_state);
  }
  paint(state);
  poll.add(function(){return fs.read('/tmp/run/wdtt-client/led.state').then(function(value){paint(parseState(value))}).catch(function(){})},3);
  return root;
 },
 handleSave:null,handleSaveApply:null,handleReset:null
});

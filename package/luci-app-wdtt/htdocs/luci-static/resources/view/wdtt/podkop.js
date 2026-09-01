'use strict';
'require view';
'require fs';
'require poll';
'require ui';
'require uci';
'require wdtt.theme18 as theme';

function parse(text) {
 var out={};
 (text||'').split('\n').forEach(function(line){var p=line.indexOf('=');if(p>0)out[line.slice(0,p)]=line.slice(p+1)});
 ['enabled','installed','guard','podkop_running','singbox_running'].forEach(function(k){out[k]=out[k]==='1'});
 return out;
}
function bytes(n) {
 n=Number(n)||0;var u=['Б','КБ','МБ','ГБ'],i=0;while(n>=1024&&i<u.length-1){n/=1024;i++}
 return (i?n.toFixed(n<10?2:1):Math.round(n))+' '+u[i];
}
function stateInfo(state) {
 var map={disabled:['Интеграция выключена','#64748b'],proxy:['Proxy','#38bdf8'],waiting:['Ожидание WireGuard','#f59e0b'],switching_vpn:['Переход на VPN…','#a78bfa'],vpn:['VPN через WDTT','#22c55e'],returning_proxy:['Возврат на Proxy…','#f59e0b'],error:['Ошибка интеграции','#ef4444']};
 return map[state]||map.disabled;
}
function setText(root,id,value){var el=root.querySelector('#'+id);if(el)el.textContent=value}
function json(text){try{return JSON.parse(text||'{}')}catch(e){return {}}}
function diagGroup(title,items){
 var ok=items.every(function(x){return x[0]}),rows=items.map(function(x){return E('div',{'class':'pk-check-row'},[E('span',{'class':'pk-check-icon '+(x[0]?'ok':'bad')},x[0]?'✓':'×'),E('span',{},x[1]),E('strong',{},x[2]||'')])});
 return E('div',{'class':'pk-check-group'},[E('div',{'class':'pk-check-head'},[E('strong',{},title),E('span',{'class':ok?'ok':'bad'},ok?'Проверки пройдены':'Обнаружены проблемы')])].concat(rows));
}
function paint(root,d) {
 var st=stateInfo(d.state),dot=root.querySelector('#pk-state-dot');setText(root,'pk-state',st[0]);if(dot){dot.style.background=st[1];dot.style.color=st[1]}
 setText(root,'pk-service',d.podkop_running?'Работает':'Остановлен');setText(root,'pk-service-sub',d.podkop_running?'Podkop во всеоружии':'Служба сейчас не активна');
 setText(root,'pk-singbox',d.singbox_running?'Работает':'Остановлен');setText(root,'pk-singbox-sub',d.singbox_running?'PID '+(d.singbox_pid||'—'):'Процесс не найден');
 var combined=d.state==='vpn';setText(root,'pk-route',combined?'Proxy + WDTT VPN':(d.mode==='vpn'?'VPN через WDTT':'Proxy'));setText(root,'pk-route-sub',combined?'main → Proxy · wdtt_vpn → '+(d.device||'wdtt_wg'):(d.mode==='vpn'?(d.device||'wdtt_wg'):'Прокси-конфигурация Podkop'));
 setText(root,'pk-guard',d.guard?'Активна':'Ожидает VPN');setText(root,'pk-guard-sub',(d.guard_packets||0)+' пакетов · '+bytes(d.guard_bytes));
 var serviceDot=root.querySelector('#pk-service-dot');if(serviceDot)serviceDot.className='pk-light '+(d.podkop_running?'ok':'bad');
 var sbDot=root.querySelector('#pk-singbox-dot');if(sbDot)sbDot.className='pk-light '+(d.singbox_running?'ok':'bad');
 var guardDot=root.querySelector('#pk-guard-dot');if(guardDot)guardDot.className='pk-light '+(d.guard?'ok':'wait');
 if(d.modem_ip)setText(root,'pk-modem-ip',d.modem_ip);if(d.vpn_ip)setText(root,'pk-vpn-ip',d.vpn_ip);
 var steps=root.querySelectorAll('.pk-step');for(var i=0;i<steps.length;i++)steps[i].classList.remove('active','done');
 if(d.state==='waiting'||d.state==='switching_vpn'){steps[0].classList.add('done');steps[1].classList.add('active')}
 else if(d.state==='vpn'){steps[0].classList.add('done');steps[1].classList.add('done');steps[2].classList.add('active')}
 else if(d.state==='returning_proxy'){steps[3].classList.add('active')}
 else if(d.state==='proxy'){steps[3].classList.add('done')}
}

return view.extend({
 load:function(){return uci.load('wdtt-client').then(function(){return Promise.all([
  fs.exec('/usr/sbin/wdttctl',['podkop','status']).catch(function(){return {stdout:'installed=0\nstate=error\n'}}),
  fs.exec('/usr/sbin/wdttctl',['podkop','ip','modem']).catch(function(){return {stdout:'не определён'}}),
  fs.exec('/usr/sbin/wdttctl',['podkop','ip','vpn']).catch(function(r){return {stdout:(r&&r.stdout)||'VPN не подключён'}})
 ]);});},
 render:function(data){
 var d=parse(data[0].stdout),modemIp=(data[1].stdout||d.modem_ip||'не определён').trim(),vpnIp=(data[2].stdout||d.vpn_ip||'VPN не подключён').trim();
  var toggle=E('input',{'type':'checkbox'}),toggleText=E('strong',{},d.enabled?'Включена':'Выключена');toggle.checked=d.enabled;toggle.disabled=!d.installed;
  var refresh=E('button',{'class':'btn','style':'border-radius:9px'},'↻ Обновить IP');
  var runDiag=E('button',{'class':'btn cbi-button-action','style':'border-radius:9px'},'Запустить диагностику'),diagResults=E('div',{'class':'pk-checks'},[E('div',{'class':'pk-small'},'Нажмите кнопку, чтобы проверить DNS, sing-box, nftables, outbounds и FakeIP.')]);
  var root=E('div',{'class':'pk-page'},[
   theme.style(),
   E('style',{},'.pk-page{--pkline:rgba(221,214,254,.14);--pkmuted:#c4b5fd}.pk-hero{padding:25px;border-radius:19px;color:#fff;background:linear-gradient(135deg,#24113f,#312e81 56%,#4338ca);box-shadow:0 14px 34px rgba(49,46,129,.25);margin-bottom:14px}.pk-top{display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap}.pk-title{font-size:28px;font-weight:780}.pk-sub{color:#ddd6fe;margin-top:5px}.pk-badge{display:flex;align-items:center;gap:9px;background:rgba(255,255,255,.1);padding:9px 14px;border-radius:999px;font-weight:700}.pk-actions{display:flex;align-items:center;gap:15px;margin-top:20px;flex-wrap:wrap}.pk-switch{display:flex;align-items:center;gap:9px;cursor:pointer;background:rgba(15,23,42,.28);padding:9px 13px;border-radius:10px}.pk-switch input{width:36px;height:19px}.pk-grid{display:grid;grid-template-columns:repeat(4,minmax(155px,1fr));gap:11px}.pk-metric,.pk-panel{background:rgba(24,32,46,.92);border:1px solid rgba(148,163,184,.14);color:#f8fafc;border-radius:15px;box-shadow:0 5px 18px rgba(0,0,0,.13)}.pk-metric{padding:18px}.pk-label{font-size:11px;text-transform:uppercase;letter-spacing:.06em;color:#94a3b8}.pk-value{font-size:21px;font-weight:750;margin:8px 0 4px;display:flex;align-items:center;gap:9px}.pk-small{color:#94a3b8;font-size:12px;min-height:18px}.pk-light{width:10px;height:10px;border-radius:50%;display:inline-block;box-shadow:0 0 13px currentColor}.pk-light.ok{color:#22c55e;background:#22c55e}.pk-light.bad{color:#ef4444;background:#ef4444}.pk-light.wait{color:#f59e0b;background:#f59e0b}.pk-wide{display:grid;grid-template-columns:1.45fr 1fr;gap:12px;margin-top:12px}.pk-panel{padding:19px}.pk-panel-title{font-size:17px;font-weight:720;margin-bottom:14px}.pk-ip{font:750 23px/1.2 monospace;color:#a7f3d0;word-break:break-all}.pk-ip-card{padding:13px;border-radius:11px;background:rgba(71,85,105,.13);border:1px solid rgba(148,163,184,.12)}.pk-ip-card+.pk-ip-card{margin-top:10px}.pk-ip-source{color:#94a3b8;font-size:11px;margin-top:6px}.pk-ip-row{display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap}.pk-flow{display:grid;grid-template-columns:repeat(4,1fr);gap:9px}.pk-step{padding:12px;border-radius:11px;background:rgba(71,85,105,.15);border:1px solid rgba(148,163,184,.12);color:#94a3b8}.pk-step b{display:block;color:#cbd5e1;margin-bottom:5px}.pk-step.done{border-color:rgba(34,197,94,.38);background:rgba(34,197,94,.09)}.pk-step.active{border-color:rgba(167,139,250,.55);background:rgba(124,58,237,.16);box-shadow:0 0 18px rgba(124,58,237,.12)}.pk-note{margin-top:12px;padding:12px;border-radius:10px;color:#ddd6fe;background:linear-gradient(90deg,rgba(76,29,149,.22),rgba(30,64,175,.12));border:1px solid rgba(167,139,250,.16)}.pk-checks{display:grid;grid-template-columns:repeat(2,1fr);gap:10px;margin-top:14px}.pk-check-group{padding:13px;border:1px solid rgba(148,163,184,.14);border-radius:11px;background:rgba(71,85,105,.1)}.pk-check-head,.pk-check-row{display:grid;grid-template-columns:auto 1fr auto;align-items:center;gap:9px}.pk-check-head{grid-template-columns:1fr auto;margin-bottom:9px}.pk-check-head .ok,.pk-check-icon.ok{color:#22c55e}.pk-check-head .bad,.pk-check-icon.bad{color:#ef4444}.pk-check-row{padding:6px 0;border-top:1px solid rgba(148,163,184,.09);font-size:12px}.pk-check-row strong{color:#cbd5e1;text-align:right}.pk-check-icon{font-weight:900}@media(max-width:900px){.pk-grid{grid-template-columns:repeat(2,1fr)}.pk-wide{grid-template-columns:1fr}.pk-flow{grid-template-columns:repeat(2,1fr)}}@media(max-width:680px){.pk-checks{grid-template-columns:1fr}}@media(max-width:520px){.pk-grid,.pk-flow{grid-template-columns:1fr}.pk-hero{padding:19px}}'),
   E('div',{'class':'pk-hero'},[
    E('div',{'class':'pk-top'},[E('div',{},[E('div',{'class':'pk-title'},'Podkop × WDTT'),E('div',{'class':'pk-sub'},'Автоматическая маршрутизация через защищённый WireGuard-туннель')]),E('div',{'class':'pk-badge'},[E('i',{'id':'pk-state-dot','class':'pk-light wait'}),E('span',{'id':'pk-state'})])]),
    E('div',{'class':'pk-actions'},[E('label',{'class':'pk-switch'},[toggle,toggleText]),E('span',{'style':'color:#ddd6fe'},'Интерфейс определяется автоматически: '+(d.device||'wdtt_wg'))])
   ]),
   E('div',{'class':'pk-grid'},[
    E('div',{'class':'pk-metric'},[E('div',{'class':'pk-label'},'Служба Podkop'),E('div',{'class':'pk-value'},[E('i',{'id':'pk-service-dot','class':'pk-light'}),E('span',{'id':'pk-service'})]),E('div',{'id':'pk-service-sub','class':'pk-small'})]),
    E('div',{'class':'pk-metric'},[E('div',{'class':'pk-label'},'Ядро sing-box'),E('div',{'class':'pk-value'},[E('i',{'id':'pk-singbox-dot','class':'pk-light'}),E('span',{'id':'pk-singbox'})]),E('div',{'id':'pk-singbox-sub','class':'pk-small'})]),
    E('div',{'class':'pk-metric'},[E('div',{'class':'pk-label'},'Текущий маршрут'),E('div',{'id':'pk-route','class':'pk-value'}),E('div',{'id':'pk-route-sub','class':'pk-small'})]),
    E('div',{'class':'pk-metric'},[E('div',{'class':'pk-label'},'Защита от петли'),E('div',{'class':'pk-value'},[E('i',{'id':'pk-guard-dot','class':'pk-light'}),E('span',{'id':'pk-guard'})]),E('div',{'id':'pk-guard-sub','class':'pk-small'})])
   ]),
   E('div',{'class':'pk-wide'},[
    E('div',{'class':'pk-panel'},[E('div',{'class':'pk-panel-title'},'Сценарий переключения'),E('div',{'class':'pk-flow'},[
     E('div',{'class':'pk-step'},[E('b',{},'1. Запуск WDTT'),'Подключение к TURN']),E('div',{'class':'pk-step'},[E('b',{},'2. WireGuard'),'Ожидание handshake']),E('div',{'class':'pk-step'},[E('b',{},'3. Podkop VPN'),'Маршрут через wdtt_wg']),E('div',{'class':'pk-step'},[E('b',{},'4. Отключение'),'Безопасный возврат Proxy'])
    ]),E('div',{'class':'pk-note'},'WDTT исключён из nftables-перехвата Podkop по системному UID. Сначала восстанавливается Proxy, затем удаляется WireGuard-интерфейс.')]),
    E('div',{'class':'pk-panel'},[E('div',{'class':'pk-ip-row'},[E('div',{'class':'pk-panel-title','style':'margin-bottom:0'},'Проверка внешних IP'),refresh]),
     E('div',{'class':'pk-ip-card','style':'margin-top:14px'},[E('div',{'class':'pk-label'},'IP модема'),E('div',{'id':'pk-modem-ip','class':'pk-ip'},modemIp||'не определён'),E('div',{'class':'pk-ip-source'},'Обычный WAN-маршрут · api.ipify.org')]),
     E('div',{'class':'pk-ip-card'},[E('div',{'class':'pk-label'},'IP VPN'),E('div',{'id':'pk-vpn-ip','class':'pk-ip'},vpnIp||'VPN не подключён'),E('div',{'class':'pk-ip-source'},'Только через '+(d.device||'wdtt_wg')+' · showip.net')])
    ])
   ]),
   E('div',{'class':'pk-panel','style':'margin-top:12px'},[
    E('div',{'class':'pk-panel-title'},'Полная диагностика Podkop'),
    E('div',{'class':'pk-small','style':'margin:-8px 0 14px'},'Оригинальные проверки Podkop: DNS, sing-box, nftables, outbounds и FakeIP. Результат wdtt_vpn относится к отдельному маршруту WDTT.'),
    runDiag,diagResults
   ]),theme.footer()
  ]);
  toggle.addEventListener('change',function(ev){var el=ev.currentTarget,on=el.checked;el.disabled=true;toggleText.textContent=on?'Включена':'Выключена';fs.exec('/usr/sbin/wdttctl',['podkop',on?'enable':'disable']).then(function(){return fs.exec('/usr/sbin/wdttctl',['podkop','status'])}).then(function(r){paint(root,parse(r.stdout));ui.addNotification(null,E('p',{},on?'Интеграция с Podkop включена.':'Podkop возвращён в Proxy.'),'info')}).catch(function(e){el.checked=!on;toggleText.textContent=!on?'Включена':'Выключена';ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){el.disabled=false})});
  refresh.addEventListener('click',function(ev){var el=ev.currentTarget;el.disabled=true;el.textContent='Проверяю…';Promise.all([
   fs.exec('/usr/sbin/wdttctl',['podkop','ip','modem','refresh']).catch(function(){return {stdout:'не определён'}}),
   fs.exec('/usr/sbin/wdttctl',['podkop','ip','vpn','refresh']).catch(function(r){return {stdout:(r&&r.stdout)||'VPN не подключён'}})
  ]).then(function(r){setText(root,'pk-modem-ip',(r[0].stdout||'не определён').trim());setText(root,'pk-vpn-ip',(r[1].stdout||'VPN не подключён').trim())}).finally(function(){el.disabled=false;el.textContent='↻ Обновить IP'})});
  runDiag.addEventListener('click',function(){runDiag.disabled=true;runDiag.textContent='Диагностика…';diagResults.replaceChildren(E('div',{'class':'pk-small'},'Выполняются проверки Podkop…'));Promise.all([
   fs.exec('/usr/bin/podkop',['check_dns_available']),fs.exec('/usr/bin/podkop',['check_sing_box']),fs.exec('/usr/bin/podkop',['check_nft_rules']),fs.exec('/usr/bin/podkop',['check_fakeip']),fs.exec('/usr/bin/podkop',['clash_api','get_proxy_latency','main-out','5000']),fs.exec('/usr/bin/podkop',['clash_api','get_proxy_latency','wdtt_vpn-out','5000'])
  ]).then(function(r){var dns=json(r[0].stdout),sb=json(r[1].stdout),nft=json(r[2].stdout),fake=json(r[3].stdout),main=json(r[4].stdout),vpn=json(r[5].stdout);diagResults.replaceChildren(
   diagGroup('DNS',[[dns.dns_status,'Основной DNS',dns.dns_server+(dns.dns_type?' ['+dns.dns_type+']':'')],[dns.dns_on_router,'DNS на роутере','Доступен'],[dns.dhcp_config_status,'DHCP содержит DNS сервер','']]),
   diagGroup('Sing-box',[[sb.sing_box_installed,'Sing-box установлен',''],[sb.sing_box_version_ok,'Версия совместима',''],[sb.sing_box_service_exist,'Сервис существует',''],[sb.sing_box_autostart_disabled,'Автостарт sing-box отключён',''],[sb.sing_box_process_running,'Процесс запущен',''],[sb.sing_box_ports_listening,'Порты слушаются','']]),
   diagGroup('Nftables',[[nft.table_exist,'Таблица существует',''],[nft.rules_mangle_exist,'Правила mangle',''],[nft.rules_mangle_output_exist,'Правила mangle output',''],[nft.rules_proxy_exist,'Правила proxy',''],[nft.rules_other_mark_exist,'Маркировка WDTT','Защита от петли']]),
   diagGroup('Outbounds',[[main.delay>0,'main',main.delay?main.delay+' мс':'Не отвечает'],[vpn.delay>0,'wdtt_vpn',vpn.delay?vpn.delay+' мс':'Не отвечает']]),
   diagGroup('FakeIP',[[fake.fakeip,'DNS роутера проходит через sing-box',fake.IP||''],[fake.fakeip,'Прокси-трафик использует FakeIP','']])
  )}).catch(function(e){diagResults.replaceChildren(E('div',{'class':'alert-message error'},e.message||String(e)))}).finally(function(){runDiag.disabled=false;runDiag.textContent='Запустить диагностику'})});
  paint(root,d);
  poll.add(function(){return fs.exec('/usr/sbin/wdttctl',['podkop','status']).then(function(r){var x=parse(r.stdout);paint(root,x);toggle.checked=x.enabled;toggleText.textContent=x.enabled?'Включена':'Выключена';if(x.state==='vpn'&&!x.vpn_ip)return fs.exec('/usr/sbin/wdttctl',['podkop','ip','vpn']).then(function(v){setText(root,'pk-vpn-ip',(v.stdout||'не определён').trim())})})},3);
  return root;
 },handleSave:null,handleSaveApply:null,handleReset:null
});

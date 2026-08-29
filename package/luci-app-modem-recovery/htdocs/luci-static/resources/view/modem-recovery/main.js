'use strict';
'require view';
'require form';
'require fs';
'require ui';
'require poll';
'require uci';

var states={
 idle:['Проверка состояния…','#94a3b8','Получение данных модема'],live_online:['Интернет есть','#22c55e','Восстановление не требуется'],live_offline:['Модем подключён, интернета нет','#ef4444','Интерфейс поднят, но проверка доступа не прошла'],interface_down:['Модем не подключён','#ef4444','Сетевой интерфейс не поднят'],preparing_after_reset:['Подготовка после сброса роутера…','#a78bfa','Остановка фонового восстановления 5gmodem'],stopping:['Отключение data-сессии…','#60a5fa','Шаг 1 из 6'],
 resetting:['Аппаратный reset через ModemManager…','#f59e0b','Шаг 2 из 6'],resetting_5gmodem:['Перезапуск модема через 5gmodem…','#f59e0b','Шаг 2 из 6'],waiting_modem:['Ожидание USB-модема…','#f59e0b','Шаг 3 из 6'],
 waiting_sim:['Ожидание готовности SIM и MBIM…','#f59e0b','Шаг 4 из 6'],connecting:['Подключение мобильной сети…','#60a5fa','Шаг 5 из 6'],reconnecting:['Повторный запуск data-сессии…','#f59e0b','Дополнительная попытка'],
 checking:['Проверка интернета…','#60a5fa','Шаг 6 из 6'],online:['Интернет восстановлен','#22c55e','Восстановление завершено'],
 connected_no_internet:['Модем подключён, интернета нет','#ef4444','Проверка не прошла'],no_modem:['Модем не найден','#ef4444','Проверьте USB-подключение'],
 reset_failed:['Ошибка аппаратного reset','#ef4444','Команда ModemManager завершилась ошибкой'],reset_failed_5gmodem:['Ошибка аппаратного reset','#ef4444','Команда 5gmodem завершилась ошибкой'],no_modemmanager:['ModemManager недоступен','#ef4444','Включите игнорирование ModemManager или установите сервис'],modem_timeout:['Модем не появился после reset','#ef4444','Истекло время ожидания'],
 subscriber_timeout:['SIM или MBIM не готовы','#ef4444','Модем появился, но subscriber не инициализирован'],interface_timeout:['Интерфейс не поднялся','#ef4444','Истекло время ожидания сети']
};
var terminal=['idle','live_online','live_offline','interface_down','online','connected_no_internet','no_modem','no_modemmanager','reset_failed','reset_failed_5gmodem','modem_timeout','subscriber_timeout','interface_timeout'];
function info(s){return states[(s||'').trim()]||states.idle}
function lastLine(log){var a=(log||'').trim().split('\n').filter(Boolean);return a.length?a[a.length-1]:'Событий пока нет'}
function liveStatus(){return fs.exec('/usr/sbin/modem-recovery-trigger',['status']).then(function(r){return r.code?'idle':(r.stdout||'idle').trim()}).catch(function(){return'idle'})}
function powerInfo(raw){try{return JSON.parse((raw&&raw.stdout)||raw||'{}')}catch(e){return{power:'unknown',method:'none'}}}

var css='.modem-ui{--card:rgba(24,32,46,.9);--line:rgba(148,163,184,.14);--muted:#94a3b8;--text:#f8fafc}.modem-ui *{box-sizing:border-box}.modem-hero{padding:24px;border-radius:18px;background:linear-gradient(135deg,#0f172a,#172554 58%,#164e63);color:#fff;box-shadow:0 14px 35px rgba(0,0,0,.18);margin-bottom:14px}.modem-hero-row{display:flex;align-items:center;justify-content:space-between;gap:18px;flex-wrap:wrap}.modem-title{font-size:27px;font-weight:750}.modem-sub{opacity:.72;margin-top:5px;max-width:720px}.modem-badge{display:inline-flex;align-items:center;gap:8px;padding:8px 13px;border-radius:999px;background:rgba(255,255,255,.1);font-weight:650}.modem-dot{width:9px;height:9px;border-radius:50%;background:currentColor;box-shadow:0 0 14px currentColor}.modem-actions{display:flex;gap:8px;flex-wrap:wrap;margin-top:20px}.modem-ui .btn{border-radius:9px}.modem-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}.modem-card{color:var(--text);background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;box-shadow:0 5px 18px rgba(0,0,0,.12)}.modem-label{color:var(--muted);font-size:12px;text-transform:uppercase;letter-spacing:.055em}.modem-big{font-size:22px;font-weight:730;margin:7px 0 3px}.modem-small{color:var(--muted);font-size:12px}.modem-panels{display:grid;grid-template-columns:1.2fr 1fr;gap:12px;margin-top:12px}.modem-card-title{font-size:17px;font-weight:700;margin-bottom:13px}.modem-log{margin:0;max-height:330px;overflow:auto;padding:14px;border-radius:10px;background:#090e17;color:#cbd5e1;border:1px solid var(--line);white-space:pre-wrap;word-break:break-word;font:12px/1.55 ui-monospace,SFMono-Regular,Consolas,monospace}.modem-note{padding:11px 13px;border-radius:9px;background:rgba(34,197,94,.09);border-left:3px solid #22c55e;color:#bbf7d0;font-size:13px}.modem-ui .cbi-map{color:var(--text);background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;margin-top:12px;box-shadow:0 5px 18px rgba(0,0,0,.12)}.modem-ui .cbi-map>h2{display:none}.modem-ui .cbi-section{border:0!important;box-shadow:none!important;background:transparent!important}.modem-ui .cbi-value{border-color:var(--line)!important}.modem-ui input,.modem-ui select{border-radius:8px!important}.modem-developer{text-align:center;color:var(--muted);font-size:12px;padding:18px 8px 4px}.modem-developer a{color:#93c5fd;text-decoration:none}@media(max-width:800px){.modem-grid,.modem-panels{grid-template-columns:1fr}.modem-hero{padding:19px}.modem-title{font-size:23px}}';

return view.extend({
 load:function(){return Promise.all([uci.load('network'),uci.load('modem-recovery'),liveStatus(),fs.read('/etc/modem-recovery.log').catch(function(){return''}),fs.exec('/usr/sbin/modem-power-control',['status']).catch(function(){return{stdout:'{}'}})])},
 render:function(data){
  var self=this,state=(data[2]||'idle').trim(),current=info(state),iface=uci.get('modem-recovery','main','interface')||'modem',probe=uci.get('modem-recovery','main','probe_ip')||'1.1.1.1',wait=uci.get('modem-recovery','main','wait_seconds')||'60',ignoreMM=uci.get('modem-recovery','main','ignore_modemmanager')==='1';
  var statusText=E('span',{},current[0]),dot=E('i',{'class':'modem-dot','style':'color:'+current[1]}),stageBig=E('div',{'class':'modem-big'},current[0]),step=E('div',{'class':'modem-small'},current[2]);
  var log=E('pre',{'class':'modem-log'},data[3]||'Журнал пока пуст.'),last=E('div',{'class':'modem-small'},lastLine(data[3]));
  var button=E('button',{'class':'btn cbi-button cbi-button-action'},'↻ Восстановить модем');
  var resetButton=E('button',{'class':'btn cbi-button cbi-button-positive'},'⟲ Восстановление после сброса роутера');
  var power=powerInfo(data[4]),powerButton=E('button',{'class':'btn cbi-button '+(power.power==='off'?'cbi-button-positive':'cbi-button-negative')},power.power==='off'?'⏻ Включить модем':'⏻ Отключить модем');
  function startRecovery(mode){button.disabled=true;resetButton.disabled=true;return fs.exec('/usr/sbin/modem-recovery-trigger',[mode]).then(function(r){if(r.code)throw new Error((r.stderr||'Не удалось запустить восстановление').trim());var x=mode==='post-reset'?states.preparing_after_reset:states.stopping;statusText.textContent=x[0];dot.style.color=x[1]}).catch(function(e){button.disabled=false;resetButton.disabled=false;ui.addNotification(null,E('p',{},e.message),'error')})}
  button.addEventListener('click',ui.createHandlerFn(this,function(){ui.showModal('Запустить восстановление модема?',[
   E('p',{},'Мобильный интернет отключится примерно на одну минуту. Система перезапустит модем, дождётся готовности SIM и MBIM, поднимет соединение и проверит интернет. Настройки DNS, APN и firewall изменены не будут.'),
   E('div',{'class':'right'},[E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',E('button',{'class':'btn cbi-button-negative','click':ui.createHandlerFn(self,function(){ui.hideModal();return startRecovery('start')})},'Начать восстановление')])
  ])}));
  resetButton.addEventListener('click',ui.createHandlerFn(this,function(){ui.showModal('Восстановление после сброса роутера',[
   E('p',{},'Используйте этот сценарий, если после сброса роутера модем бесконечно показывает «Установка соединения». Фоновое восстановление 5gmodem будет временно остановлено, затем система дождётся полной готовности SIM и MBIM.'),
   E('div',{'class':'right'},[E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',E('button',{'class':'btn cbi-button-negative','click':ui.createHandlerFn(self,function(){ui.hideModal();return startRecovery('post-reset')})},'Восстановить после сброса')])
  ])}));
  function setPower(mode){powerButton.disabled=true;return fs.exec('/usr/sbin/modem-power-control',[mode]).then(function(r){var x=powerInfo(r);if(r.code||x.success===false)throw new Error(x.error||(r.stderr||'Команда питания не выполнена'));power.power=mode==='off'?'off':'starting';powerButton.textContent=mode==='off'?'⏻ Включить модем':'Включение…';powerButton.className='btn cbi-button '+(mode==='off'?'cbi-button-positive':'cbi-button-action')}).catch(function(e){powerButton.disabled=false;ui.addNotification(null,E('p',{},e.message||String(e)),'error')})}
  powerButton.addEventListener('click',ui.createHandlerFn(this,function(){
   if(power.power==='off')return setPower('on');
   ui.showModal('Отключить питание модема?',[E('p',{},'Мобильный интернет и WDTT остановятся. Модем останется отключённым до нажатия «Включить модем».'),E('div',{'class':'right'},[E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',E('button',{'class':'btn cbi-button-negative','click':ui.createHandlerFn(self,function(){ui.hideModal();return setPower('off')})},'Отключить питание')])]);
  }));

  var m=new form.Map('modem-recovery','Параметры восстановления','');
  var s=m.section(form.NamedSection,'main','modem','Параметры восстановления');
  var io=s.option(form.ListValue,'interface','Сетевой интерфейс','Логический интерфейс мобильного подключения в OpenWrt.');
  var seen={}; function addIf(name,label){if(!name||seen[name]||name==='loopback')return;seen[name]=true;io.value(name,label||name);}
  addIf('modem','Модем · modem'); uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))addIf(name,name+' · '+proto);}); addIf(iface,iface+' · текущий'); io.default='modem'; io.rmempty=false;
  var im=s.option(form.Flag,'ignore_modemmanager','Игнорировать ModemManager','Включите для luci-app-5gmodem: аппаратный reset выполняется его средствами, а подключение проверяется через QMI/MBIM-интерфейс OpenWrt.'); im.default='0'; im.rmempty=false;
  s.option(form.Value,'probe_ip','IP для проверки интернета').default='1.1.1.1';
  var w=s.option(form.Value,'wait_seconds','Ожидание модема, секунд');w.datatype='range(20,120)';w.default='60';
  var a=s.option(form.Flag,'auto_recover','Автовосстановление после загрузки');a.default='1';a.rmempty=false;
  var d=s.option(form.Value,'boot_delay','Проверка после загрузки, секунд');d.datatype='range(30,300)';d.default='90';d.depends('auto_recover','1');

  poll.add(function(){return Promise.all([liveStatus(),fs.read('/etc/modem-recovery.log').catch(function(){return''}),fs.exec('/usr/sbin/modem-power-control',['status']).catch(function(){return{stdout:'{}'}})]).then(function(r){
   var st=(r[0]||'idle').trim(),x=info(st),busy=terminal.indexOf(st)<0;statusText.textContent=x[0];stageBig.textContent=x[0];dot.style.color=x[1];step.textContent=x[2];button.disabled=busy;resetButton.disabled=busy;log.textContent=r[1]||'Журнал пока пуст.';last.textContent=lastLine(r[1]);
   power=powerInfo(r[2]);powerButton.disabled=busy||power.method==='none';powerButton.textContent=power.power==='off'?'⏻ Включить модем':(power.power==='on'?'⏻ Отключить модем':'Проверка питания…');powerButton.className='btn cbi-button '+(power.power==='off'?'cbi-button-positive':'cbi-button-negative');
  })},2);

  return Promise.resolve(m.render()).then(function(formNode){return E('div',{'class':'modem-ui'},[
   E('style',{},css),
   E('div',{'class':'modem-hero'},[
    E('div',{'class':'modem-hero-row'},[E('div',{},[E('div',{'class':'modem-title'},'Восстановление модема'),E('div',{'class':'modem-sub'},'Аппаратный reset после звонка на SIM или зависшей data-сессии. Поддерживаются ModemManager и luci-app-5gmodem.')]),E('div',{'class':'modem-badge'},[dot,statusText])]),
    E('div',{'class':'modem-actions'},[button,resetButton,powerButton])
   ]),
   E('div',{'class':'modem-grid'},[
    E('div',{'class':'modem-card'},[E('div',{'class':'modem-label'},'Интерфейс'),E('div',{'class':'modem-big'},iface),E('div',{'class':'modem-small'},ignoreMM?'5gmodem · QMI/MBIM':'ModemManager · mmcli')]),
    E('div',{'class':'modem-card'},[E('div',{'class':'modem-label'},'Проверка интернета'),E('div',{'class':'modem-big'},probe),E('div',{'class':'modem-small'},'DNS для проверки не используется')]),
    E('div',{'class':'modem-card'},[E('div',{'class':'modem-label'},'Текущее состояние'),stageBig,step])
   ]),
   E('div',{'class':'modem-panels'},[
    E('div',{'class':'modem-card'},[E('div',{'class':'modem-card-title'},'Журнал восстановления'),log]),
    E('div',{'class':'modem-card'},[E('div',{'class':'modem-card-title'},'Безопасный сценарий'),E('div',{'class':'modem-note'},'DNS, APN, firewall и маршруты не изменяются.'),E('div',{'style':'height:15px'}),E('div',{'class':'modem-label'},'Последнее событие'),last,E('div',{'style':'height:15px'}),E('div',{'class':'modem-label'},'Максимальное ожидание'),E('div',{'class':'modem-big'},wait+' сек')])
   ]),formNode,E('div',{'class':'modem-developer'},['Modem Recovery LuCI v1.0-r14 · Разработчик: Jordan_Dias · ',E('a',{'href':'https://t.me/Jordan_Dias','target':'_blank','rel':'noreferrer'},'Telegram разработчика')])
  ])});
 }
});

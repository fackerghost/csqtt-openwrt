'use strict';
'require view'; 'require form'; 'require uci';
'require csqtt.theme26 as theme';
return view.extend({
 load:function(){return Promise.all([uci.load('network'),uci.load('csqtt-client')]);},
 render: function() {
 var m=new form.Map('csqtt-client','CSQTT VPN','Клиент для уже установленного CSQTT-сервера.');
 var s=m.section(form.NamedSection,'main','csqtt','Подключение');
 s.option(form.Flag,'enabled','Включено');
  var o=s.option(form.Value,'peer','Сервер CSQTT','IP или домен сервера и порт'); o.datatype='hostport';
  o=s.option(form.Value,'password','Пароль CSQTT'); o.password=true;
  o=s.option(form.ListValue,'turn_source','Источник TURN','VK Workspace / VK Teams получает гостевые TURN-креды без VK-аккаунта и хешей. Режим VK Calls оставлен для совместимости со старыми ручными хешами.');
  o.value('vk_teams','VK Workspace / VK Teams · без VK-аккаунта');
  o.value('vk_calls','VK Calls · старые ручные хеши'); o.default='vk_teams';
  s.option(form.Value,'device_id','Device ID').default='openwrt-router';
 s.option(form.Value,'listen','Локальный UDP endpoint').default='127.0.0.1:9001';
  o=s.option(form.ListValue,'workers','TURN-потоки','18 — рекомендуемый старт для роутера; увеличивайте только после проверки нагрузки и стабильности.'); ['9','18','27','36','45','54','72','90','108','126'].forEach(function(v){o.value(v)}); o.default='18';
 o=s.option(form.ListValue,'captcha_mode','Капча'); o.value('auto','Авто'); o.value('rjs','RJS'); o.value('wv','Только ручная'); o.default='auto';
 o=s.option(form.ListValue,'obfs','RTP-маскировка'); o.value('audio','Audio'); o.value('video','Video'); o.default='audio';
 o=s.option(form.ListValue,'turn_transport','Транспорт до TURN','UDP рекомендуется. TCP/TLS нужен только в сетях, где UDP ограничен.'); o.value('udp','UDP · быстрее и ниже задержка'); o.value('tcp-tls','TCP/TLS · для сетей с блокировкой UDP'); o.default='udp';
 o=s.option(form.Value,'mtu','MTU'); o.datatype='range(1280,1500)'; o.default='1380';
 o=s.option(form.ListValue,'wan_interface','Исходящий интерфейс','Через этот интерфейс CSQTT подключается к серверу. Можно выбрать обычный WAN, мобильный модем или другой настроенный uplink.');
 var selected=uci.get('csqtt-client','main','wan_interface')||'wan',seen={};
 function addUplink(name,label){if(!name||seen[name]||name==='loopback'||name==='csqtt_tun')return;seen[name]=true;o.value(name,label||name);}
 addUplink('wan','WAN · wan');
 uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))addUplink(name,name+' · '+proto);});
 addUplink(selected,selected+' · текущий'); o.default='wan'; o.rmempty=false;
 s.option(form.Value,'dns_server','DNS только для CSQTT','auto — первый DNS, полученный WAN-интерфейсом; настройки DNS роутера не меняются.').default='auto';
 s.option(form.Value,'lan_zone','LAN-зона firewall').default='lan';
 s.option(form.Value,'wg_iface','Имя TUN-интерфейса','Внутреннее имя сохранено для совместимости с существующей конфигурацией Podkop.').default='csqtt-tun';
 var l=m.section(form.NamedSection,'main','csqtt','Индикация и физическая кнопка','Управление штатным двухцветным индикатором и кнопкой роутера.');
 l.tab('led','Индикация'); l.tab('button','Кнопка');
 o=l.taboption('led',form.Flag,'led_enabled','Управлять индикатором','Показывать состояние модема, Podkop и CSQTT цветом штатного LED.'); o.default='1'; o.rmempty=false;
 o=l.taboption('led',form.ListValue,'modem_interface','Интерфейс модема','Логический интерфейс OpenWrt, используемый для проверки состояния и прохождения пакетов.');
 var modemSelected=uci.get('csqtt-client','main','modem_interface')||'modem',modemSeen={};
 function addModemIf(name,label){if(!name||modemSeen[name]||name==='loopback'||name==='csqtt_tun')return;modemSeen[name]=true;o.value(name,label||name);}
 addModemIf('modem','Модем · modem'); uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))addModemIf(name,name+' · '+proto);}); addModemIf(modemSelected,modemSelected+' · текущий'); o.default='modem'; o.rmempty=false;
 o=l.taboption('led',form.Value,'led_probe_ip','Адрес проверки Интернета'); o.datatype='ipaddr'; o.default='1.1.1.1';
 o=l.taboption('led',form.ListValue,'led_poll_seconds','Частота обновления'); [['2','2 секунды'],['3','3 секунды'],['5','5 секунд'],['10','10 секунд']].forEach(function(v){o.value(v[0],v[1])}); o.default='3';
 o=l.taboption('led',form.Value,'led_red','Красный канал LED'); o.default='red:status';
 o=l.taboption('led',form.Value,'led_blue','Синий канал LED'); o.default='blue:status';
 o=l.taboption('button',form.Flag,'button_toggle','Кнопка включает и выключает CSQTT','Включайте только когда хотите передать физическую кнопку от старого WDTT новому CSQTT.'); o.default='0'; o.rmempty=false;
 return Promise.resolve(m.render()).then(function(formNode){return E('div',{'class':'csqtt-ui'},[
  theme.style(),theme.hero('Настройки CSQTT','Параметры сервера, исходящего интерфейса, TURN-транспорта и локального TUN. DNS роутера здесь не изменяется.','⚙'),
  E('div',{'class':'csqtt-grid-3'},[
   theme.card('Исходящий интерфейс','CSQTT может работать через WAN или мобильный модем.',[E('div',{'class':'csqtt-big','style':'color:#22c55e'},selected),E('div',{'class':'csqtt-label'},'Выбирается ниже в настройках')]),
    theme.card('Источник TURN','VK Workspace не требует VK-аккаунта, хешей и ссылок на звонки. Хеши нужны только для устаревшего VK Calls.',E('a',{'href':L.url('admin/services/csqtt/home'),'class':'btn'},'Открыть состояние')),
   theme.card('Безопасность DNS','Резолвер используется только процессом CSQTT.',E('div',{'class':'csqtt-note'},'Системный DNS OpenWrt остаётся без изменений.'))
  ]),
  E('div',{'class':'csqtt-card','style':'margin:14px 0;background:linear-gradient(135deg,rgba(15,23,42,.96),rgba(30,41,59,.92));border-color:rgba(96,165,250,.22)'},[
   E('div',{'class':'csqtt-card-title'},'Индикация состояния'),
   E('div',{'class':'csqtt-note','style':'margin-bottom:12px'},'Штатный индикатор автоматически показывает главный статус подключения.'),
   E('div',{'style':'display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:9px'},[
    E('div',{'class':'csqtt-note'},[E('b',{'style':'color:#60a5fa'},'● Синий горит'),E('br'), 'Интернет есть, Podkop работает в режиме Proxy']),
    E('div',{'class':'csqtt-note'},[E('b',{'style':'color:#60a5fa'},'● Синий мигает'),E('br'), 'CSQTT запускается или ждёт TUN']),
    E('div',{'class':'csqtt-note'},[E('b',{'style':'color:#c084fc'},'● Фиолетовый'),E('br'), 'CSQTT и TUN работают']),
    E('div',{'class':'csqtt-note'},[E('b',{'style':'color:#f87171'},'● Красный мигает'),E('br'), 'Ошибка CSQTT или восстановление модема']),
    E('div',{'class':'csqtt-note'},[E('b',{'style':'color:#ef4444'},'● Красный горит'),E('br'), 'Модем не обнаружен или пакеты не проходят'])
   ])
  ]),formNode,theme.footer()
 ])});
}});

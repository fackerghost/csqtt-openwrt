'use strict';
'require view'; 'require form'; 'require uci'; 'require fs';
'require wdtt.theme18 as theme';
return view.extend({
 load:function(){return Promise.all([uci.load('network'),uci.load('wdtt-client')]);},
 render: function() {
 var m=new form.Map('wdtt-client','WDTT VPN','Клиент для уже установленного WDTT-сервера.');
 var s=m.section(form.NamedSection,'main','wdtt','Подключение');
 s.option(form.Flag,'enabled','Включено');
 var o=s.option(form.Value,'peer','Сервер DTLS','IP_или_домен:порт'); o.datatype='hostport';
 o=s.option(form.Value,'password','Пароль WDTT'); o.password=true;
 s.option(form.Value,'device_id','Device ID').default='openwrt-router';
 s.option(form.Value,'listen','Локальный UDP endpoint').default='127.0.0.1:9000';
 o=s.option(form.ListValue,'workers','TURN-потоки','9 — рекомендуемый режим для роутера; большее число увеличивает нагрузку и расход трафика.'); ['9','18','27','36'].forEach(function(v){o.value(v)}); o.default='9';
 o=s.option(form.ListValue,'captcha_mode','Капча'); o.value('auto','Авто'); o.value('rjs','RJS'); o.value('wv','Только ручная'); o.default='auto';
 o=s.option(form.ListValue,'obfs','RTP-маскировка'); o.value('audio','Audio'); o.value('video','Video'); o.default='audio';
 o=s.option(form.Value,'mtu','MTU'); o.datatype='range(1280,1500)'; o.default='1380';
 o=s.option(form.ListValue,'wan_interface','Исходящий интерфейс','Через этот интерфейс WDTT подключается к серверу. Можно выбрать обычный WAN, мобильный модем или другой настроенный uplink.');
 var selected=uci.get('wdtt-client','main','wan_interface')||'wan',seen={};
 function addUplink(name,label){if(!name||seen[name]||name==='loopback'||name==='wdtt_wg')return;seen[name]=true;o.value(name,label||name);}
 addUplink('wan','WAN · wan');
 uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))addUplink(name,name+' · '+proto);});
 addUplink(selected,selected+' · текущий'); o.default='wan'; o.rmempty=false;
 s.option(form.Value,'dns_server','DNS только для WDTT','auto — первый DNS, полученный WAN-интерфейсом; настройки DNS роутера не меняются.').default='auto';
 s.option(form.Value,'lan_zone','LAN-зона firewall').default='lan';
 s.option(form.Value,'wg_iface','Имя WireGuard').default='wdtt-wg';
 var l=m.section(form.NamedSection,'main','wdtt','Индикация и физическая кнопка','Управление штатным двухцветным индикатором и кнопкой роутера.');
 l.tab('led','Индикация'); l.tab('button','Кнопка');
 o=l.taboption('led',form.Flag,'led_enabled','Управлять индикатором','Показывать состояние модема, Podkop, WDTT и WireGuard цветом штатного LED.'); o.default='1'; o.rmempty=false;
 o=l.taboption('led',form.ListValue,'modem_interface','Интерфейс модема','Логический интерфейс OpenWrt, используемый для проверки состояния и прохождения пакетов.');
 var modemSelected=uci.get('wdtt-client','main','modem_interface')||'modem',modemSeen={};
 function addModemIf(name,label){if(!name||modemSeen[name]||name==='loopback'||name==='wdtt_wg')return;modemSeen[name]=true;o.value(name,label||name);}
 addModemIf('modem','Модем · modem'); uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))addModemIf(name,name+' · '+proto);}); addModemIf(modemSelected,modemSelected+' · текущий'); o.default='modem'; o.rmempty=false;
 o=l.taboption('led',form.Value,'led_probe_ip','Адрес проверки Интернета'); o.datatype='ipaddr'; o.default='1.1.1.1';
 o=l.taboption('led',form.ListValue,'led_poll_seconds','Частота обновления'); [['2','2 секунды'],['3','3 секунды'],['5','5 секунд'],['10','10 секунд']].forEach(function(v){o.value(v[0],v[1])}); o.default='3';
 o=l.taboption('led',form.Value,'led_red','Красный канал LED'); o.default='red:status';
 o=l.taboption('led',form.Value,'led_blue','Синий канал LED'); o.default='blue:status';
 o=l.taboption('button',form.Flag,'button_toggle','Кнопка включает и выключает WDTT','Одно нажатие переключает WDTT. Защита от повторного запуска не допускает двойного переключения.'); o.default='1'; o.rmempty=false;
 o=l.taboption('button',form.ListValue,'button_backend','Обработчик физической кнопки','Авто выбирает hotplug 5gmodem, если он установлен, иначе стандартный обработчик OpenWrt/ModemManager.');
 o.value('auto','Автоматически'); o.value('modemmanager','OpenWrt / ModemManager'); o.value('5gmodem','luci-app-5gmodem'); o.default='auto'; o.rmempty=false;
 m.on_after_commit=function(){return fs.exec('/usr/sbin/wdtt-button-setup',['install'])};
 return Promise.resolve(m.render()).then(function(formNode){return E('div',{'class':'wdtt-ui'},[
  theme.style(),theme.hero('Настройки WDTT','Параметры сервера, исходящего интерфейса, TURN-транспорта и локального WireGuard. DNS роутера здесь не изменяется.','⚙'),
  E('div',{'class':'wdtt-grid-3'},[
   theme.card('Исходящий интерфейс','WDTT может работать через WAN или мобильный модем.',[E('div',{'class':'wdtt-big','style':'color:#22c55e'},selected),E('div',{'class':'wdtt-label'},'Выбирается ниже в настройках')]),
   theme.card('VK-хэши','Добавляются только на главной странице.',E('a',{'href':L.url('admin/services/wdtt/home'),'class':'btn'},'+ Добавить ссылку VK')),
   theme.card('Безопасность DNS','Резолвер используется только процессом WDTT.',E('div',{'class':'wdtt-note'},'Системный DNS OpenWrt остаётся без изменений.'))
  ]),
  E('div',{'class':'wdtt-card','style':'margin:14px 0;background:linear-gradient(135deg,rgba(15,23,42,.96),rgba(30,41,59,.92));border-color:rgba(96,165,250,.22)'},[
   E('div',{'class':'wdtt-card-title'},'Индикация состояния'),
   E('div',{'class':'wdtt-note','style':'margin-bottom:12px'},'Штатный индикатор автоматически показывает главный статус подключения.'),
   E('div',{'style':'display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:9px'},[
    E('div',{'class':'wdtt-note'},[E('b',{'style':'color:#60a5fa'},'● Синий горит'),E('br'), 'Интернет есть, Podkop работает в режиме Proxy']),
    E('div',{'class':'wdtt-note'},[E('b',{'style':'color:#60a5fa'},'● Синий мигает'),E('br'), 'WDTT запускается или ждёт WireGuard']),
    E('div',{'class':'wdtt-note'},[E('b',{'style':'color:#c084fc'},'● Фиолетовый'),E('br'), 'WDTT и WireGuard работают']),
    E('div',{'class':'wdtt-note'},[E('b',{'style':'color:#f87171'},'● Красный мигает'),E('br'), 'Ошибка WDTT или восстановление модема']),
    E('div',{'class':'wdtt-note'},[E('b',{'style':'color:#ef4444'},'● Красный горит'),E('br'), 'Модем не обнаружен или пакеты не проходят'])
   ])
  ]),formNode,theme.footer()
 ])});
}});

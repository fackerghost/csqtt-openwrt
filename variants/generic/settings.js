'use strict';
'require view'; 'require form'; 'require uci';
'require wdtt.theme18 as theme';
return view.extend({
 load:function(){return Promise.all([uci.load('network'),uci.load('wdtt-client')]);},
 render:function(){
  var m=new form.Map('wdtt-client','WDTT VPN','Универсальный клиент для уже установленного WDTT-сервера.');
  var s=m.section(form.NamedSection,'main','wdtt','Подключение');
  s.option(form.Flag,'enabled','Включено');
  var o=s.option(form.Value,'peer','Сервер DTLS','IP_или_домен:порт');o.datatype='hostport';
  o=s.option(form.Value,'password','Пароль WDTT');o.password=true;
  s.option(form.Value,'device_id','Device ID').default='openwrt-router';
  s.option(form.Value,'listen','Локальный UDP endpoint').default='127.0.0.1:9000';
  o=s.option(form.ListValue,'workers','TURN-потоки');['9','18','27','36'].forEach(function(v){o.value(v)});o.default='9';
  o=s.option(form.ListValue,'captcha_mode','Капча');o.value('auto','Авто');o.value('rjs','RJS');o.value('wv','Только ручная');o.default='auto';
  o=s.option(form.ListValue,'obfs','RTP-маскировка');o.value('audio','Audio');o.value('video','Video');o.default='audio';
  o=s.option(form.Value,'mtu','MTU');o.datatype='range(1280,1500)';o.default='1380';
  o=s.option(form.ListValue,'wan_interface','Исходящий интерфейс','Через этот интерфейс WDTT подключается к серверу. Выберите WAN, мобильный модем или другой настроенный uplink.');
  var selected=uci.get('wdtt-client','main','wan_interface')||'wan',seen={};
  function add(name,label){if(!name||seen[name]||name==='loopback'||name==='wdtt_wg')return;seen[name]=true;o.value(name,label||name);}
  add('wan','WAN · wan');
  uci.sections('network','interface',function(n){var name=n['.name'],proto=n.proto||'интерфейс';if(/^[A-Za-z0-9_]+$/.test(name||''))add(name,name+' · '+proto);});
  add(selected,selected+' · текущий');o.default='wan';o.rmempty=false;
  s.option(form.Value,'dns_server','DNS только для WDTT','auto — первый DNS выбранного интерфейса; системный DNS роутера не меняется.').default='auto';
  s.option(form.Value,'lan_zone','LAN-зона firewall').default='lan';
  s.option(form.Value,'wg_iface','Имя WireGuard').default='wdtt-wg';
  return Promise.resolve(m.render()).then(function(formNode){return E('div',{'class':'wdtt-ui'},[
   theme.style(),theme.hero('Настройки WDTT','Универсальная сборка без аппаратно-зависимой индикации.','⚙'),
   E('div',{'class':'wdtt-grid-3'},[
    theme.card('Исходящий интерфейс','WDTT работает через выбранный uplink.',[E('div',{'class':'wdtt-big','style':'color:#22c55e'},selected),E('div',{'class':'wdtt-label'},'WAN, модем или другой интерфейс')]),
    theme.card('VK-хэши','Добавляются на главной странице.',E('a',{'href':L.url('admin/services/wdtt/home'),'class':'btn'},'+ Добавить ссылку VK')),
    theme.card('Безопасность DNS','Резолвер используется только процессом WDTT.',E('div',{'class':'wdtt-note'},'Системный DNS OpenWrt остаётся без изменений.'))
   ]),formNode,theme.footer()
  ])});
 }
});

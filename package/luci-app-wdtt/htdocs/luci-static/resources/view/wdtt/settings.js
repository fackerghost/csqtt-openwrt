'use strict';
'require view'; 'require form';
'require wdtt.theme11 as theme';
return view.extend({ render: function() {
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
 s.option(form.Value,'wan_interface','WAN-интерфейс').default='wan';
 s.option(form.Value,'dns_server','DNS только для WDTT','auto — первый DNS, полученный WAN-интерфейсом; настройки DNS роутера не меняются.').default='auto';
 s.option(form.Value,'lan_zone','LAN-зона firewall').default='lan';
 s.option(form.Value,'wg_iface','Имя WireGuard').default='wdtt-wg';
 return Promise.resolve(m.render()).then(function(formNode){return E('div',{'class':'wdtt-ui'},[
  theme.style(),theme.hero('Настройки WDTT','Параметры сервера, TURN-транспорта и локального WireGuard. DNS роутера здесь не изменяется.','⚙'),
  E('div',{'class':'wdtt-grid-3'},[
   theme.card('Рекомендуемый режим','Оптимальный баланс для WH3000 Pro.',[E('div',{'class':'wdtt-big','style':'color:#22c55e'},'9 воркеров'),E('div',{'class':'wdtt-label'},'Audio · MTU 1380')]),
   theme.card('VK-хэши','Добавляются только на главной странице.',E('a',{'href':L.url('admin/services/wdtt/home'),'class':'btn'},'+ Добавить ссылку VK')),
   theme.card('Безопасность DNS','Резолвер используется только процессом WDTT.',E('div',{'class':'wdtt-note'},'Системный DNS OpenWrt остаётся без изменений.'))
  ]),formNode,theme.footer()
 ])});
}});

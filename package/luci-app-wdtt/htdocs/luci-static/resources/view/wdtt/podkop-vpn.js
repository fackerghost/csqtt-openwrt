'use strict';
'require view';
'require form';
'require uci';
'require view.podkop.section as podkopSection';

return view.extend({
 load:function(){return uci.load('podkop')},
 render:function(){
  var m=new form.Map('podkop','Маршруты WDTT VPN','Эта секция использует оригинальные поля Podkop. Пока WDTT выключен, она хранится как шаблон и не участвует в маршрутизации. После WireGuard handshake секция активируется через wdtt_wg.');
  var s=m.section(form.NamedSection,'wdtt_vpn',uci.get('podkop','wdtt_vpn')||'wdtt_template','WDTT VPN · wdtt_wg');
  s.addremove=false;
  podkopSection.createSectionContent(s);
  s.children=s.children.filter(function(option){return option.option!=='connection_type'&&option.option!=='interface'});
  var o=s.option(form.Flag,'wdtt_full_tunnel','Весь трафик LAN через wdtt_wg','Добавляет приоритетный маршрут для всей подсети br-lan. Если выключено, через VPN идут только выбранные ниже списки, домены, IP и подсети.');
  o.default='1';o.rmempty=false;
  return m.render();
 }
});

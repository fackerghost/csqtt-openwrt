'use strict';
'require view';
'require fs';
'require ui';
'require csqtt.theme26 as theme';

return view.extend({
 load:function(){return Promise.all([
  fs.read('/tmp/run/csqtt-client/captcha.json').catch(function(){return '{}'}),
  fs.read('/tmp/run/csqtt-client/state').catch(function(){return 'stopped'})
 ])},
 render:function(data){
  var d={}; try{d=JSON.parse(data[0])}catch(e){}
  var active=!!d.url, state=(data[1]||'').trim();
  var input=E('textarea',{'rows':4,'placeholder':'success_token или полный URL после прохождения капчи','autocomplete':'off','spellcheck':'false'});
  var send=E('button',{'class':'btn cbi-button cbi-button-action'},'Передать токен CSQTT');
  send.addEventListener('click',ui.createHandlerFn(this,function(){
   var v=input.value.trim(),m=v.match(/[?&#]success_token=([^&#]+)/);
   if(m)v=decodeURIComponent(m[1]);
   if(!v){ui.addNotification(null,E('p',{},'Вставьте токен или URL результата капчи.'),'error');return}
   send.disabled=true;
   return fs.exec('/usr/sbin/csqttctl',['captcha-token',v]).then(function(){
    input.value='';ui.addNotification(null,E('p',{},'Токен передан клиенту. Ожидайте подключения.'),'info');
   }).catch(function(e){ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){send.disabled=false});
  }));
  var badge=E('span',{'class':'csqtt-badge','style':'color:'+(active?'#fbbf24':'#22c55e')},[
   E('i',{'class':'csqtt-dot'}),active?'Ожидается решение':'Запроса нет'
  ]);
  return E('div',{'class':'csqtt-ui'},[
   theme.style(),theme.hero('Капча CSQTT','Автоматическое решение используется первым; ручной ввод нужен только по запросу VK.','✓',badge),
   E('div',{'class':'csqtt-grid'},[
    theme.card('Текущий запрос',active?'VK запросил дополнительную проверку.':'Сейчас CSQTT не ожидает ручную капчу.',[
     active?E('a',{'href':d.url,'target':'_blank','rel':'noreferrer','class':'btn cbi-button cbi-button-action'},'Открыть капчу VK ↗'):E('div',{'class':'csqtt-note'},'Ничего делать не нужно. Клиент продолжает работать автоматически.'),
     E('div',{'class':'csqtt-spacer'}),E('div',{'class':'csqtt-label'},'Состояние клиента'),E('div',{'class':'csqtt-big'},state||'stopped')
    ]),
    theme.card('Ручной токен','После прохождения проверки вставьте success_token либо весь итоговый URL.',[
     input,E('div',{'class':'csqtt-spacer'}),E('div',{'class':'csqtt-toolbar'},send)
    ])
   ]),theme.footer()
  ]);
 },handleSave:null,handleSaveApply:null,handleReset:null
});

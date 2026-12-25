'use strict';
'require view'; 'require uci'; 'require ui'; 'require fs';
'require csqtt.theme25 as theme';

function decodeLink(value) {
 var text=(value||'').trim();
 if(text.slice(0,8).toLowerCase()==='csqtt://') return decodeCsqttLink(text);
 var prefix='csqtt://';
 if (text.slice(0,prefix.length).toLowerCase()!==prefix) throw new Error('Ссылка должна начинаться с csqtt:// или csqtt://');
 var raw=text.slice(prefix.length).replace(/\s+/g,''), bin;
 try { bin=atob(raw); } catch(e) { throw new Error('Некорректный Base64 в CSQTT-ссылке'); }
 var bytes=new Uint8Array(bin.length);
 for(var i=0;i<bin.length;i++) bytes[i]=bin.charCodeAt(i);
 var data;
 try { data=JSON.parse(new TextDecoder('utf-8').decode(bytes)); } catch(e) { throw new Error('Не удалось разобрать данные CSQTT-ссылки'); }
 if(data.vpn!=='csqtt-in') throw new Error('Ссылка предназначена не для CSQTT-клиента');
 if(!data.ip || !data.dtls || !data.pass || !data.hash) throw new Error('В ссылке отсутствует сервер, порт, пароль или хеш');
 var port=Number(data.dtls);
 if(!Number.isInteger(port) || port<1 || port>65535) throw new Error('Некорректный DTLS-порт');
 return {name:String(data.name||''), peer:(String(data.ip).indexOf(':')>=0?'['+String(data.ip)+']':String(data.ip))+':'+port,
  password:String(data.pass), hashes:String(data.hash), subscription:String(data.sub||'')};
}

function decodeCsqttLink(text) {
 var rest=text.slice(8), host='', port=0, password='', hashes=[];
 if(rest.toLowerCase().slice(0,8)==='connect?') {
  var query=rest.slice(8).replace(/&amp;/g,'&'), values={};
  query.split(/[&;]/).forEach(function(part){var p=part.indexOf('=');if(p>0)values[part.slice(0,p).toLowerCase()]=part.slice(p+1)});
  function dec(v){try{return decodeURIComponent(String(v||'').replace(/\+/g,'%2B'))}catch(e){throw new Error('Некорректное кодирование csqtt:// ссылки')}}
  if(dec(values.v)!=='2')throw new Error('Поддерживается версия csqtt:// v2');
  host=dec(values.host);port=Number(dec(values.peer));password=dec(values.password);
  if(values.hashes)hashes=String(values.hashes).split('+').map(dec);
 } else {
  var legacy=rest.match(/^([^@]+)@\[?([^\]]+)\]?:(\d+)$/);
  if(!legacy)throw new Error('Некорректная csqtt:// ссылка');
  try{password=decodeURIComponent(legacy[1]);host=legacy[2];port=Number(legacy[3])}catch(e){throw new Error('Некорректная csqtt:// ссылка')}
 }
 if(!host||!password||!Number.isInteger(port)||port<1||port>65535)throw new Error('В ссылке отсутствует сервер, порт или пароль');
 hashes=hashes.map(function(h){return extractHashes(h)[0]});
 return {name:'CSQTT',peer:(host.indexOf(':')>=0?'['+host+']':host)+':'+port,password:password,hashes:hashes.join(','),subscription:''};
}

function extractHashes(value) {
 var out=[];
 (value||'').split(/[\s,]+/).forEach(function(item){
  item=item.trim(); if(!item) return;
  var m=item.match(/(?:https?:\/\/)?(?:m\.)?vk\.(?:com|ru)\/call\/join\/([^?#/]+)/i);
  var hash=m?m[1]:item;
  try { hash=decodeURIComponent(hash); } catch(e) {}
  if(!/^[A-Za-z0-9_-]{10,}$/.test(hash)) throw new Error('Не удалось получить хеш из: '+item);
  if(out.indexOf(hash)<0) out.push(hash);
 });
 if(!out.length) throw new Error('Вставьте хотя бы одну VK-ссылку или хеш');
 return out;
}

return view.extend({
 load:function(){return uci.load('csqtt-client')},
 render:function(){
  var workspace=(uci.get('csqtt-client','main','turn_source')||'vk_teams')!=='vk_calls';
  var input=E('textarea',{'rows':6,'style':'font-family:monospace','placeholder':'csqtt://connect?v=2&host=…','autocomplete':'off','spellcheck':'false'});
  var info=E('p',{'style':'opacity:.75'},'Ссылка обрабатывается только в браузере. Пароль будет записан в закрытую конфигурацию UCI и не выводится после импорта.');
  var button=E('button',{'class':'btn cbi-button cbi-button-action'},'Импортировать');
  button.addEventListener('click',ui.createHandlerFn(this,function(){
   var d;
   try { d=decodeLink(input.value); } catch(e) { ui.addNotification(null,E('p',{},e.message),'error'); return; }
   button.disabled=true;
   uci.set('csqtt-client','main','peer',d.peer);
   uci.set('csqtt-client','main','password',d.password);
   uci.set('csqtt-client','main','hashes',d.hashes);
   return uci.save().then(function(){return uci.apply()}).then(function(){
    input.value='';
    var count=d.hashes.split(',').filter(function(v){return v.trim()}).length;
    ui.addNotification(null,E('p',{},'Импортировано: '+(d.name||d.peer)+'; хешей: '+count+'. Настройки сохранены.'),'info');
   }).catch(function(e){ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){button.disabled=false});
  }));
  var vkInput=E('textarea',{'rows':5,'style':'font-family:monospace','placeholder':'https://vk.com/call/join/…\nhttps://vk.com/call/join/…','autocomplete':'off','spellcheck':'false'});
  var current=(uci.get('csqtt-client','main','hashes')||'').split(',').filter(function(v){return v.trim()});
  var countText=E('span',{},String(current.length));
  var vkButton=E('button',{'class':'btn cbi-button cbi-button-action'},'Добавить хеши');
  vkButton.addEventListener('click',ui.createHandlerFn(this,function(){
   var added;
   try { added=extractHashes(vkInput.value); } catch(e) { ui.addNotification(null,E('p',{},e.message),'error'); return; }
   var all=(uci.get('csqtt-client','main','hashes')||'').split(',').map(function(v){return v.trim()}).filter(Boolean);
   var before=all.length;
   added.forEach(function(v){if(all.indexOf(v)<0)all.push(v)});
   uci.set('csqtt-client','main','hashes',all.join(',')); vkButton.disabled=true;
   return uci.save().then(function(){return uci.apply()}).then(function(){
    vkInput.value=''; countText.textContent=String(all.length);
    ui.addNotification(null,E('p',{},'Добавлено новых хешей: '+(all.length-before)+'. Всего сохранено: '+all.length+'.'),'info');
   }).catch(function(e){ui.addNotification(null,E('p',{},e.message||String(e)),'error')}).finally(function(){vkButton.disabled=false});
  }));
  var resetButton=E('button',{'class':'btn cbi-button cbi-button-negative'},'Сбросить данные сервера');
  resetButton.addEventListener('click',function(){
   ui.showModal('Сброс данных CSQTT',[
    E('p',{},'Будут удалены адрес сервера, пароль и все сохранённые источники TURN. Клиент остановится, а автозапуск будет выключен.'),
    E('p',{},'Пакет CSQTT, настройки интерфейса, Podkop и старый WDTT останутся без изменений.'),
    E('div',{'class':'right'},[
     E('button',{'class':'btn','click':ui.hideModal},'Отмена'),' ',
     E('button',{'class':'btn cbi-button-negative','click':ui.createHandlerFn(this,function(ev){
      ev.currentTarget.disabled=true;
      return fs.exec('/usr/sbin/csqttctl',['reset-server']).then(function(){
       ui.hideModal();
       ui.addNotification(null,E('p',{},'Данные сервера CSQTT удалены. Теперь можно импортировать новую ссылку.'),'info');
       window.setTimeout(function(){location.reload()},700);
      }).catch(function(e){
       ev.currentTarget.disabled=false;
       ui.addNotification(null,E('p',{},e.message||String(e)),'error');
      });
     })},'Да, сбросить')
    ])
   ]);
  });
  var hashCard=workspace
   ? theme.card('VK Workspace','Для режима VK Workspace VK-хеши и ссылки на звонки не нужны.',[
      E('div',{'class':'csqtt-note'},'Клиент сам получает гостевую комнату VK Teams и TURN-креды. Импортируйте только ссылку CSQTT или укажите адрес сервера и пароль вручную.')
     ])
   : theme.card('Добавить ссылки VK','Сохраняется только безопасная часть после /call/join/. Дубликаты пропускаются.',[
      E('div',{'class':'csqtt-note'},['Сейчас сохранено хэшей: ',countText]),E('div',{'class':'csqtt-spacer'}),vkInput,E('div',{'class':'csqtt-toolbar'},vkButton)
     ]);
  return E('div',{'class':'csqtt-ui'},[
   theme.style(), theme.hero('Импорт CSQTT','Добавление сервера CSQTT без ручного разбора параметров.','↧'),
   E('div',{'class':'csqtt-grid'},[
    theme.card('Импорт CSQTT-ссылки','Используйте ссылку csqtt://, созданную актуальным сервером CSQTT.',[
     input,info,E('div',{'class':'csqtt-toolbar'},button)
    ]),
    hashCard,
    theme.card('Сброс конфигурации сервера','Используйте перед переходом на новый сервер CSQTT.',[
     E('div',{'class':'csqtt-note'},'Будут очищены только адрес сервера, пароль и источники TURN. Остальные настройки сохранятся.'),
     E('div',{'class':'csqtt-spacer'}),resetButton
    ])
   ]),theme.footer()
  ]);
 }, handleSave:null,handleSaveApply:null,handleReset:null
});

'use strict';
'require view';
'require fs';
'require poll';
'require csqtt.theme25 as theme';

function lines(stdout){return (stdout||'').split('\n').filter(function(x){return /csqtt|csqtt|TURN|TUN/i.test(x)})}
function count(list,re){return list.filter(function(x){return re.test(x)}).length}

return view.extend({
 load:function(){return fs.exec('/sbin/logread',['-l','600'])},
 render:function(result){
  var initial=lines(result.stdout), auto=true;
  var pre=E('pre',{'class':'csqtt-log'},initial.join('\n')||'Журнал CSQTT пока пуст.');
  var total=E('div',{'class':'csqtt-big'},String(initial.length));
  var errors=E('div',{'class':'csqtt-big','style':'color:#f87171'},String(count(initial,/ошиб|error|failed/i)));
  var reconnects=E('div',{'class':'csqtt-big','style':'color:#fbbf24'},String(count(initial,/переподключ|reconnect/i)));
  var autoBox=E('input',{'type':'checkbox','checked':true,'change':function(ev){auto=ev.currentTarget.checked}});
  function update(){return fs.exec('/sbin/logread',['-l','600']).then(function(r){
   var l=lines(r.stdout);pre.textContent=l.join('\n')||'Журнал CSQTT пока пуст.';total.textContent=String(l.length);errors.textContent=String(count(l,/ошиб|error|failed/i));reconnects.textContent=String(count(l,/переподключ|reconnect/i));
  })}
  var refresh=E('button',{'class':'btn cbi-button cbi-button-action','click':function(){return update()}},'↻ Обновить');
  var bottom=E('button',{'class':'btn','click':function(){pre.scrollTop=pre.scrollHeight}},'В конец ↓');
  poll.add(function(){return auto?update():Promise.resolve()},4);
  return E('div',{'class':'csqtt-ui'},[
   theme.style(),theme.hero('Журнал CSQTT','События TURN, TUN, транспорта и автоматического восстановления потоков.','≡'),
   E('div',{'class':'csqtt-grid-3'},[
    theme.card('Записей','Последние 600 системных строк',total),
    theme.card('Ошибок','Совпадения error / failed / ошибка',errors),
    theme.card('Переподключений','Штатные и аварийные ротации',reconnects)
   ]),
   E('div',{'class':'csqtt-spacer'}),
   theme.card('События','Обновление каждые 4 секунды.',[
    E('div',{'class':'csqtt-toolbar','style':'margin-bottom:12px'},[refresh,bottom,E('label',{'style':'display:flex;align-items:center;gap:7px;margin-left:auto'},[autoBox,'Автообновление'])]),pre
   ]),theme.footer()
  ]);
 },handleSave:null,handleSaveApply:null,handleReset:null
});

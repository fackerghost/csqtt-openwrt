'use strict';
'require baseclass';

var css = '.csqtt-ui{--card:rgba(24,32,46,.9);--line:rgba(148,163,184,.14);--muted:#94a3b8;--text:#f8fafc;--blue:#60a5fa;--green:#22c55e;--amber:#f59e0b;--red:#ef4444}.csqtt-ui *{box-sizing:border-box}.csqtt-hero{padding:24px;border-radius:18px;background:linear-gradient(135deg,#0f172a,#172554 58%,#164e63);color:#fff;box-shadow:0 14px 35px rgba(0,0,0,.18);margin-bottom:14px}.csqtt-hero-row{display:flex;justify-content:space-between;align-items:center;gap:18px;flex-wrap:wrap}.csqtt-title{font-size:27px;font-weight:750;letter-spacing:-.5px}.csqtt-sub{opacity:.72;margin-top:5px;max-width:720px}.csqtt-icon{display:grid;place-items:center;width:48px;height:48px;border-radius:14px;background:rgba(255,255,255,.1);font-size:24px}.csqtt-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}.csqtt-grid-3{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}.csqtt-card{color:var(--text);background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;box-shadow:0 5px 18px rgba(0,0,0,.12)}.csqtt-card-title{font-size:17px;font-weight:700;margin-bottom:4px}.csqtt-card-sub{color:var(--muted);font-size:13px;margin-bottom:15px}.csqtt-label{color:var(--muted);font-size:12px;text-transform:uppercase;letter-spacing:.055em}.csqtt-big{font-size:23px;font-weight:730;margin:6px 0}.csqtt-badge{display:inline-flex;align-items:center;gap:8px;padding:7px 12px;border-radius:999px;background:rgba(255,255,255,.1);font-weight:650}.csqtt-dot{width:9px;height:9px;border-radius:50%;background:currentColor;box-shadow:0 0 14px currentColor}.csqtt-toolbar{display:flex;align-items:center;gap:8px;flex-wrap:wrap}.csqtt-ui .btn{border-radius:9px}.csqtt-ui textarea,.csqtt-ui input[type=text],.csqtt-ui input[type=password]{border-radius:9px!important}.csqtt-ui textarea{width:100%;padding:11px!important;background:rgba(15,23,42,.55)!important;color:var(--text)!important;border:1px solid var(--line)!important}.csqtt-note{padding:11px 13px;border-radius:9px;background:rgba(59,130,246,.1);border-left:3px solid #3b82f6;color:#bfdbfe;font-size:13px}.csqtt-log{margin:0;max-height:430px;overflow:auto;padding:14px;border-radius:10px;background:#090e17;color:#cbd5e1;border:1px solid var(--line);white-space:pre-wrap;word-break:break-word;font:12px/1.55 ui-monospace,SFMono-Regular,Consolas,monospace}.csqtt-ui .cbi-map{color:var(--text);background:var(--card);border:1px solid var(--line);border-radius:14px;padding:18px;margin-top:12px;box-shadow:0 5px 18px rgba(0,0,0,.12)}.csqtt-ui .cbi-map>h2,.csqtt-ui .cbi-map>div:first-of-type{display:none}.csqtt-ui .cbi-section{border:0!important;box-shadow:none!important;background:transparent!important}.csqtt-ui .cbi-value{border-color:var(--line)!important}.csqtt-ui .cbi-value-description{color:var(--muted)!important}.csqtt-ui .cbi-input-text,.csqtt-ui select{border-radius:8px!important}.csqtt-spacer{height:12px}.csqtt-developer{text-align:center;color:var(--muted);font-size:12px;padding:18px 8px 4px}.csqtt-developer a{color:#93c5fd;text-decoration:none}.csqtt-developer a:hover{text-decoration:underline}@media(max-width:800px){.csqtt-grid,.csqtt-grid-3{grid-template-columns:1fr}.csqtt-hero{padding:19px}.csqtt-title{font-size:23px}}';

return baseclass.extend({
 style: function(){ return E('style',{},css); },
 hero: function(title, subtitle, icon, right){
  return E('div',{'class':'csqtt-hero'},E('div',{'class':'csqtt-hero-row'},[
   E('div',{},[E('div',{'class':'csqtt-title'},title),E('div',{'class':'csqtt-sub'},subtitle)]),
   right || E('div',{'class':'csqtt-icon'},icon || '●')
  ]));
 },
 card: function(title, subtitle, children, attrs){
  var nodes=[E('div',{'class':'csqtt-card-title'},title)];
  if(subtitle)nodes.push(E('div',{'class':'csqtt-card-sub'},subtitle));
  if(Array.isArray(children))nodes=nodes.concat(children);else if(children)nodes.push(children);
  return E('div',Object.assign({'class':'csqtt-card'},attrs||{}),nodes);
 },
 footer: function(){
  return E('div',{'class':'csqtt-developer'},['CSQTT LuCI v2.1.9-r1 · Разработчик: Jordan_Dias · ',E('a',{'href':'https://t.me/Jordan_Dias','target':'_blank','rel':'noreferrer'},'Telegram разработчика')]);
 }
});

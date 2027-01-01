package com.w4ndmr.app.browser.adblock

/**
 * Turns `##+js(...)` filters into a self-contained script. Only a small, auditable set of
 * scriptlets is implemented; unknown names are skipped rather than failing the whole page.
 */
object Scriptlets {

    val supported: Set<String> = setOf(
        "set-constant", "abort-on-property-read", "aopr", "abort-on-property-write", "aopw",
        "no-setTimeout-if", "nostif", "no-setInterval-if", "nosiif",
        "remove-attr", "ra", "remove-class", "rc", "nowebrtc"
    )

    fun build(calls: List<Scriptlet>): String? {
        val usable = calls.filter { it.name in supported }
        if (usable.isEmpty()) return null
        val encoded = usable.joinToString(",") { call ->
            val args = call.args.joinToString(",") { "\"" + escape(it) + "\"" }
            "[\"${escape(call.name)}\",[$args]]"
        }
        return """
            (function(){
              if(window.__w4ndmrScriptlets){return;}
              window.__w4ndmrScriptlets=true;
              var calls=[$encoded];
              function parts(p){return String(p).split('.').filter(function(s){return s.length;});}
              function constant(v){
                if(v==='noopFunc'){return function(){};}
                if(v==='trueFunc'){return function(){return true;};}
                if(v==='falseFunc'){return function(){return false;};}
                if(v==='emptyArr'){return [];}
                if(v==='emptyObj'){return {};}
                if(v==='undefined'){return undefined;}
                if(v==='null'){return null;}
                if(v==='true'){return true;}
                if(v==='false'){return false;}
                if(/^-?\d+(\.\d+)?$/.test(v)){return Number(v);}
                return v;
              }
              function define(obj,key,getter){
                try{Object.defineProperty(obj,key,{get:getter,set:function(){},configurable:false});}catch(e){}
              }
              function walk(prop){
                var list=parts(prop),obj=window;
                for(var i=0;i<list.length-1;i++){
                  var next=obj[list[i]];
                  if(next===undefined){try{obj[list[i]]={};}catch(e){return null;}next=obj[list[i]];}
                  if(next===null||typeof next!=='object'){return null;}
                  obj=next;
                }
                return list.length?{obj:obj,key:list[list.length-1]}:null;
              }
              function setConstant(prop,value){
                var t=walk(prop);if(!t){return;}
                define(t.obj,t.key,function(){return constant(value);});
              }
              function abortRead(prop){
                var t=walk(prop);if(!t){return;}
                define(t.obj,t.key,function(){throw new ReferenceError('aborted');});
              }
              function abortWrite(prop){
                var t=walk(prop);if(!t){return;}
                try{Object.defineProperty(t.obj,t.key,{get:function(){return undefined;},
                  set:function(){throw new ReferenceError('aborted');},configurable:false});}catch(e){}
              }
              function wrapTimer(owner,name,needle){
                var original=owner[name];
                if(typeof original!=='function'){return;}
                owner[name]=function(fn,delay){
                  var text=typeof fn==='function'?String(fn):String(fn);
                  if(needle&&text.indexOf(needle)!==-1){return 0;}
                  return original.apply(owner,arguments);
                };
              }
              function removeAttr(selector,attr){
                var apply=function(){try{
                  document.querySelectorAll(selector).forEach(function(el){el.removeAttribute(attr);});
                }catch(e){}};
                apply();
                document.addEventListener('DOMContentLoaded',apply);
              }
              function removeClass(selector,cls){
                var apply=function(){try{
                  document.querySelectorAll(selector).forEach(function(el){el.classList.remove(cls);});
                }catch(e){}};
                apply();
                document.addEventListener('DOMContentLoaded',apply);
              }
              calls.forEach(function(call){
                var name=call[0],args=call[1]||[];
                try{
                  if(name==='set-constant'){setConstant(args[0],args[1]);}
                  else if(name==='abort-on-property-read'||name==='aopr'){abortRead(args[0]);}
                  else if(name==='abort-on-property-write'||name==='aopw'){abortWrite(args[0]);}
                  else if(name==='no-setTimeout-if'||name==='nostif'){wrapTimer(window,'setTimeout',args[0]);}
                  else if(name==='no-setInterval-if'||name==='nosiif'){wrapTimer(window,'setInterval',args[0]);}
                  else if(name==='remove-attr'||name==='ra'){removeAttr(args[0],args[1]);}
                  else if(name==='remove-class'||name==='rc'){removeClass(args[0],args[1]);}
                  else if(name==='nowebrtc'){
                    try{delete window.RTCPeerConnection;delete window.webkitRTCPeerConnection;}catch(e){}
                  }
                }catch(e){}
              });
            })();
        """.trimIndent()
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
}

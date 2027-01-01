package com.w4ndmr.app.browser.translate

import org.json.JSONArray

/**
 * Injected snippets. Collection and application walk the document with the same filter, so
 * element order stays stable between the two steps.
 */
object PageTranslateScript {

    const val MAX_BLOCKS = 40

    private const val SELECTOR = "p,li,h1,h2,h3,h4,h5,h6,td,blockquote,figcaption,dd"

    private val collectFilter =
        "var t=(els[i].textContent||'').trim();if(t.length>1&&t.length<600){out.push(t);k++;}"

    const val DETECT_LANGUAGE =
        "(function(){return document.documentElement.lang||navigator.language||'';})()"

    val collect: String = """
        (function(){
          var els=document.querySelectorAll('$SELECTOR');
          var out=[];
          var k=0;
          for(var i=0;i<els.length&&out.length<$MAX_BLOCKS;i++){$collectFilter}
          return JSON.stringify(out);
        })()
    """.trimIndent()

    fun apply(translations: List<String>): String {
        val json = JSONArray(translations).toString()
        return """
            (function(){
              var els=document.querySelectorAll('$SELECTOR');
              var tr=$json;
              var k=0;
              for(var i=0;i<els.length&&k<tr.length;i++){
                var t=(els[i].textContent||'').trim();
                if(t.length>1&&t.length<600){
                  if(tr[k]){els[i].textContent=tr[k];}
                  k++;
                }
              }
              return k;
            })()
        """.trimIndent()
    }
}

// Gera legacy.html: a mesma página do index.html, convertida para navegadores antigos
// (projetores e TVs Android com WebView desatualizado). Roda sozinho no GitHub Actions.
import { readFileSync, writeFileSync } from 'node:fs';
import { transformSync } from 'esbuild';

let html = readFileSync('index.html', 'utf8');

// 1. tira o redirecionamento (senão a versão antiga mandaria pra ela mesma)
html = html.replace(/<script id="legacy-check">[\s\S]*?<\/script>\n?/, '');

// 2. JavaScript: converte sintaxe nova (?. , catch sem variável etc.) para Chrome 58
html = html.replace(/<script>([\s\S]*?)<\/script>/g, (m, code) => {
  const out = transformSync(code, { loader: 'js', target: 'chrome58', charset: 'utf8' }).code;
  return '<script>' + out + '</script>';
});

// 3. CSS: troca funções que o Chrome antigo não entende por valores fixos equivalentes
html = html.replace(/<style>([\s\S]*?)<\/style>/, (m, css) => {
  css = css
    .replace(/inset:0/g, 'top:0;right:0;bottom:0;left:0')
    .replace(/clamp\(\s*[^,()]+,\s*([^,()]+),\s*[^,()]+\)/g, '$1')
    .replace(/min\(\s*([0-9.]+px)\s*,\s*calc\([^()]*\)\s*\)/g, '$1')
    .replace(/min\(\s*[0-9.]+px\s*,\s*([0-9.]+vw)\s*\)/g, '$1')
    .replace(/min\(\s*([0-9.]+px)\s*,\s*[0-9.]+vw\s*\)/g, '$1')
    .replace(/max\(\s*[0-9.]+px\s*,\s*(calc\([^()]*\([^()]*\)[^()]*\))\s*\)/g, '$1')
    .replace(/color-mix\(in srgb,\s*(var\(--[\w-]+\))[^)]*\)/g, '$1');
  return '<style>' + css + '</style>';
});

// 4. "gap" em flexbox só existe a partir do Chrome 84: recria o espaçamento com margens
const gapPolyfill = `<script>
// se algo der errado num aparelho antigo, mostra o erro na tela para dar pra contar o que aconteceu
window.onerror=function(msg,src,line){try{var b=document.getElementById('legacy-err');if(!b){b=document.createElement('div');b.id='legacy-err';
b.style.cssText='position:fixed;left:0;right:0;bottom:0;z-index:99999;background:#ee6a4e;color:#141414;font:14px sans-serif;padding:8px 12px';
(document.body||document.documentElement).appendChild(b);}
var v=(navigator.userAgent.match(/Chrome\\/([0-9]+)/)||[])[1]||'?';b.textContent='Erro: '+msg+' (linha '+line+') · Chrome '+v;}catch(e){}};
(function(){
  var t=document.createElement('div');t.style.cssText='display:flex;flex-direction:column;row-gap:1px;position:absolute';
  t.appendChild(document.createElement('div'));t.appendChild(document.createElement('div'));
  document.documentElement.appendChild(t);var ok=t.scrollHeight===1;t.parentNode.removeChild(t);
  if(ok)return;
  function fix(){
    var all=document.querySelectorAll('body *');
    for(var i=0;i<all.length;i++){
      var el=all[i],cs=getComputedStyle(el);
      if(cs.display.indexOf('flex')<0)continue;
      var cg=parseFloat(cs.columnGap)||0,rg=parseFloat(cs.rowGap)||0;if(!cg&&!rg)continue;
      var col=cs.flexDirection.indexOf('column')===0,kids=el.children,first=true;
      for(var k=0;k<kids.length;k++){var c=kids[k];
        if(getComputedStyle(c).position==='absolute'||getComputedStyle(c).position==='fixed')continue;
        if(first){first=false;continue;}
        if(col){if(rg)c.style.marginTop=rg+'px';}else{if(cg)c.style.marginLeft=cg+'px';}
      }
    }
  }
  var pending=false;function later(){if(pending)return;pending=true;setTimeout(function(){pending=false;fix();},50);}
  document.addEventListener('DOMContentLoaded',function(){fix();new MutationObserver(later).observe(document.body,{childList:true,subtree:true});});
})();
</script>
`;
html = html.replace('</head>', gapPolyfill + '</head>');
html = html.replace('<title>', '<meta name="robots" content="noindex">\n<title>');

writeFileSync('legacy.html', html);
console.log('legacy.html', html.length, 'bytes');

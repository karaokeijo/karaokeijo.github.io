// Gera legacy.html: a mesma página do index.html, convertida para navegadores antigos
// (projetores e TVs Android com WebView desatualizado). Roda sozinho no GitHub Actions.
import { readFileSync, writeFileSync } from 'node:fs';
import { transformSync } from 'esbuild';

let html = readFileSync('index.html', 'utf8');

// 1. tira o redirecionamento (senão a versão antiga mandaria pra ela mesma)
html = html.replace(/<script id="legacy-check">[\s\S]*?<\/script>\n?/, '');

// 2. JavaScript: converte sintaxe nova (?. , catch sem variável etc.) para Chrome 58
html = html.replace(/<script>([\s\S]*?)<\/script>/g, (m, code) => {
  // a biblioteca de conexão com o celular (mqtt 5) não roda em Chrome antigo; a versão 4 tem a mesma API
  code = code.replace(/https:\/\/unpkg\.com\/mqtt@5[^'"`]*/g, 'https://unpkg.com/mqtt@4.3.8/dist/mqtt.min.js');
  // scripts de CDN com crossorigin: se derem erro, a faixa vermelha mostra qual arquivo foi
  code = code.replace("s.src = src;", "s.src = src; if (/unpkg|jsdelivr/.test(src)) s.crossOrigin = 'anonymous';");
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
  // "gap" em flexbox só existe a partir do Chrome 84: vira margem entre os filhos (calculado uma vez, sem custo durante o uso)
  css = css.replace(/([^{}]+)\{([^{}]*)\}/g, (m, sel, body) => {
    const g = body.match(/(?:^|;)\s*gap:\s*([^;!]+)/);
    if (!g || /display:\s*(inline-)?grid/.test(body) || /grid-template/.test(body)) return m;
    const [rg, cg = rg] = g[1].trim().split(/\s+/);
    const col = /flex-direction:\s*column/.test(body);
    const val = col ? rg : cg;
    if (!val || val === '0') return m;
    const sels = sel.split(',').map(x => x.trim()).filter(Boolean);
    // a regra nova fica logo depois da original, então vale nas mesmas larguras de tela (@media)
    return m + sels.map(x => x + '>*+*').join(',') + '{' + (col ? 'margin-top:' + val + ';margin-left:0' : 'margin-left:' + val) + '}';
  });
  // menu do topo: no computador e na TV os botões ficam soltos dentro do cabeçalho
  css += '\n@media (min-width:861px){.hnav>*+*{margin-top:0;margin-left:var(--s2)}}';
  return '<style>' + css + '</style>';
});

// 4. mostra erros na tela
const gapPolyfill = `<script>
// sem "gap", o espaço entre ícone e texto some; põe cada texto solto dos botões num <span> pra margem funcionar
(function(){
  function wrap(root){
    if(!root||root.nodeType!==1)return;
    var list=root.matches&&root.matches('.btn,button,.badge,.tag')?[root]:[];
    var found=root.querySelectorAll?root.querySelectorAll('.btn,button,.badge,.tag'):[];
    for(var i=0;i<found.length;i++)list.push(found[i]);
    for(var j=0;j<list.length;j++){var b=list[j];if(b.children.length===0)continue;
      for(var n=b.firstChild;n;n=n.nextSibling){if(n.nodeType===3&&/\\S/.test(n.nodeValue)){var sp=document.createElement('span');b.insertBefore(sp,n);sp.appendChild(n);n=sp;}}}
  }
  document.addEventListener('DOMContentLoaded',function(){wrap(document.body);
    new MutationObserver(function(ms){for(var i=0;i<ms.length;i++){var m=ms[i];
      if(m.target.nodeType===1&&m.target.closest&&m.target.closest('.btn,button'))wrap(m.target.closest('.btn,button'));
      for(var k=0;k<m.addedNodes.length;k++)wrap(m.addedNodes[k]);}}).observe(document.body,{childList:true,subtree:true});});
})();
// se algo der errado num aparelho antigo, mostra o erro na tela para dar pra contar o que aconteceu
window.onerror=function(msg,src,line){try{var b=document.getElementById('legacy-err');if(!b){b=document.createElement('div');b.id='legacy-err';
b.style.cssText='position:fixed;left:0;right:0;bottom:0;z-index:99999;background:#ee6a4e;color:#141414;font:14px sans-serif;padding:8px 12px';
(document.body||document.documentElement).appendChild(b);}
var v=(navigator.userAgent.match(/Chrome\\/([0-9]+)/)||[])[1]||'?';var f=(src||'').split('/').pop().split('?')[0];b.textContent='Erro: '+msg+(f?' em '+f:'')+' (linha '+line+') · Chrome '+v;}catch(e){}};
</script>
`;
html = html.replace('</head>', gapPolyfill + '</head>');
html = html.replace('<title>', '<meta name="robots" content="noindex">\n<title>');

writeFileSync('legacy.html', html);
console.log('legacy.html', html.length, 'bytes');

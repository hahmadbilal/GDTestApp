#!/usr/bin/env python3
"""Build a page that renders every ```mermaid block in diagrams/*.md with Mermaid 11 and exposes
window.results = {results: [{file, block, ok, error?}]}.
Usage: python3 mermaid-render-check.py <diagrams-dir> <out-dir>; then serve <out-dir> on 127.0.0.1,
open it in a browser and read window.results (no Node needed)."""
import glob, json, os, re, sys
src, out = sys.argv[1], sys.argv[2]
blocks = [{"file": os.path.basename(f), "n": i + 1, "src": b}
          for f in sorted(glob.glob(os.path.join(src, "*.md")))
          for i, b in enumerate(re.findall(r"```mermaid\n(.*?)```", open(f).read(), re.S))]
os.makedirs(out, exist_ok=True)
open(os.path.join(out, "index.html"), "w").write("""<!DOCTYPE html><html><head><meta charset="utf-8"><title>mermaid check</title>
<script src="https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.min.js"></script></head><body><div id="out"></div><script>
const blocks=%s; window.results=null;
(async()=>{mermaid.initialize({startOnLoad:false});const res=[];
for(const [i,b] of blocks.entries()){try{const {svg}=await mermaid.render('d'+i,b.src);
const d=document.createElement('div');d.innerHTML='<h3>'+b.file+' #'+b.n+'</h3>'+svg;document.getElementById('out').appendChild(d);
res.push({file:b.file,block:b.n,ok:true,svgBytes:svg.length});}catch(e){res.push({file:b.file,block:b.n,ok:false,error:String(e.message||e)});}}
window.results={mermaid:'11',results:res};})();</script></body></html>""" % json.dumps(blocks))
print(len(blocks), "blocks")

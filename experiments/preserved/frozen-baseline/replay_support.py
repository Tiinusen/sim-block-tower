"""Shared input binding for the two historical independent domain replays."""
from pathlib import Path
import collections, gzip, subprocess, zlib
from restore import ROOT, sha, safe, read, verify, output_dir

def checked(row):
    p=safe(ROOT,row['path']);b=p.read_bytes()
    assert sha(b)==row['sha256'] and len(b)==row.get('bytes',len(b)),p
    return p

def prepare(here,output):
    output=output_dir(output)
    m=read(here/'replay-manifest.json')
    src=verify(here/'tested-source-manifest.json',output/'tested-source')
    assert read(here/'tested-source-manifest.json')['archive_sha256']==m['tested_source_archive_sha256']
    raw={x['member']:checked(x) for x in m['raw']}
    assert {n:h for h,n in (l.split('  ',1) for l in raw['SHA256-SOURCE.txt'].read_text(encoding='utf-8-sig').splitlines())}=={r['member']:r['sha256'] for r in src}
    oracles={x['member']:checked(x) for x in m['oracles']}
    trace=next(p for k,p in raw.items() if k.endswith('.tsv'))
    journal=next(p for k,p in raw.items() if k.endswith('.journal'))
    token=raw['k3-session.token'].read_text().strip()
    rows=[l.split('\t',3) for l in trace.read_text(encoding='utf-8-sig').splitlines()]
    assert all(len(r)==4 and r[1]==token for r in rows)
    manifest=journal.parent/'saved-witness/saved-witness-manifest.json'
    assert sha(manifest.read_bytes())==m['saved_witness_manifest_sha256']
    witnesses=[]
    for row in read(manifest):
        p=safe(ROOT,row['path']);b=p.read_bytes()
        assert p.is_relative_to(journal.parent) and sha(b)==row['sha256']
        witnesses.append((row,p,b))
    return output,trace,journal,rows,oracles,witnesses

def compile_core(output,oracles):
    classes=output/'classes';classes.mkdir()
    sources=sorted((output/'tested-source/src/main/java/com/simblocktower/foundation').rglob('*.java'))
    assert sources
    subprocess.run(['javac','--release','21','-encoding','UTF-8','-d',str(classes),*map(str,sources),*map(str,oracles)],check=True,timeout=180)
    return classes

def replay(classes,oracle,journal,copy,args):
    b=journal.read_bytes();copy.write_bytes(b)
    result=subprocess.run(['java','-cp',str(classes),oracle,str(copy),*map(str,args)],check=True,capture_output=True,text=True,timeout=90)
    assert journal.read_bytes()==b and copy.read_bytes().startswith(b)
    print(result.stdout.strip(),flush=True)
    return result.stdout

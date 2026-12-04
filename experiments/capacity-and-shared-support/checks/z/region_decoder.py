"""Independent diagnostic for the exported current-version Anvil chunks, not a production reader.
Reject unsupported compression, malformed NBT, missing sections, or unknown block states.
Compare the terminal saved cells of each phase to the corresponding logged samples."""
import base64, io, struct, gzip, zlib, zipfile, sys
from collections import Counter
from pathlib import Path

def need(condition, reason):
    if not condition: raise ValueError(reason)
class NBT:
    def __init__(self, data): self.f=io.BytesIO(data)
    def read(self,n):
        need(0<=n<=len(self.f.getbuffer()),'length out of bounds')
        b=self.f.read(n);need(len(b)==n,'truncated NBT');return b
    def num(self,fmt): return struct.unpack('>'+fmt,self.read(struct.calcsize('>'+fmt)))[0]
    def text(self):return self.read(self.num('H')).decode('utf-8')
    def value(self,t,d=0):
        need(d<64,'NBT depth')
        if t in range(1,7):return self.num({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
        if t==8:return self.text()
        if t in (7,11,12):
            n=self.num('i');need(0<=n<=1_000_000,'array length')
            if t==7:return self.read(n)
            fmt='i' if t==11 else 'q';return struct.unpack('>'+str(n)+fmt,self.read(n*struct.calcsize(fmt)))
        if t==9:
            kind=self.num('B');n=self.num('i');need(0<=n<=1_000_000 and (kind!=0 or n==0),'list length/type');return [self.value(kind,d+1) for _ in range(n)]
        if t==10:
            obj={}
            while (kind:=self.num('B'))!=0:
                name=self.text();need(name not in obj,'duplicate NBT key');obj[name]=self.value(kind,d+1)
            return obj
        raise ValueError('unsupported tag '+str(t))
    def root(self):
        need(self.num('B')==10,'not compound');self.text();r=self.value(10);need(not self.f.read(1),'trailing bytes');return r

def chunk(region,x,z):
    i=4*((x%32)+(z%32)*32);start=int.from_bytes(region[i:i+3],'big')*4096;count=region[i+3]*4096
    need(start>=8192 and count>0 and start+count<=len(region),'missing chunk or invalid extent')
    n=int.from_bytes(region[start:start+4],'big');need(1<n<=count-4,'chunk payload length')
    need(region[start+4]==2,'unsupported compression (expected zlib)')
    c=NBT(zlib.decompress(region[start+5:start+4+n])).root()
    need((c['xPos'],c['zPos'])==(x,z),'chunk position mismatch');need(c['Status']=='minecraft:full','not full chunk')
    return c

def fingerprint(p):
    static={'minecraft:air':'air','minecraft:stone_bricks':'stone','minecraft:iron_block':'iron','minecraft:glass':'glass','minecraft:obsidian':'obsidian'}
    if isinstance(p,str):name=p;props={}
    else:
        name=p.get('id',p.get(''));props=p.get('properties',{});need(set(p) in ({''},{'id','properties'}),'unknown state encoding')
    if name in static:
        need(not props,'unexpected static properties');return static[name]
    if name=='minecraft:iron_door':
        # 26.3 codec elides the complete default state; other states are explicit.
        if not props:props={'facing':'north','hinge':'left','half':'lower','open':'false','powered':'false'}
        need(set(props)=={'facing','hinge','half','open','powered'} and props['powered']=='false' and props['facing'] in ('north','south','east','west') and props['hinge'] in ('left','right') and props['half'] in ('lower','upper') and props['open'] in ('false','true'),'invalid iron door state')
        return 'lift-door:'+props['facing']+':'+props['hinge']+':'+props['half']+':'+('open' if props['open']=='true' else 'closed')
    if name=='minecraft:sand':
        need(not props,'unexpected sand properties');return 'foreign:Block{minecraft:sand}'
    if name=='minecraft:water':
        need(set(props)=={'level'} and props['level'] in {str(n) for n in range(16)},'unexpected water properties');return 'foreign:Block{minecraft:water}[level='+props['level']+']'
    need(name=='minecraft:oak_door' and set(props)=={'facing','half','hinge','open','powered'},'unsupported saved state')
    return 'foreign:Block{'+name+'}['+','.join(k+'='+props[k] for k in sorted(props))+']'
def block(c,x,y,z):
    matches=[s for s in c['sections'] if s['Y']==y//16];need(len(matches)==1,'missing or duplicate section')
    s=matches[0]['block_states'];p=s['palette'];need(len(p)>0,'empty palette')
    if len(p)==1:need(not s.get('data'),'unexpected singleton data');return fingerprint(p[0])
    bits=max(4,(len(p)-1).bit_length());per=64//bits;index=((y&15)*16+(z&15))*16+(x&15)
    data=s['data'];need(len(data)==(4096+per-1)//per,'unexpected packed length')
    idx=(data[index//per]>>((index%per)*bits))&((1<<bits)-1);need(idx<len(p),'invalid palette index');return fingerprint(p[idx])

def check(path,phase,labels):
    with zipfile.ZipFile(path) as a:
        token=a.read('k3-session.token').decode().strip();trace=next(n for n in a.namelist() if n.endswith('events-'+token+'.tsv'))
        region=a.read(next(n for n in a.namelist() if f'storage-phase{phase}' in n and n.endswith('r.2.2.mca')))
        level=NBT(gzip.decompress(a.read(next(n for n in a.namelist() if f'storage-phase{phase}' in n and n.endswith('level.dat'))))).root()
        chunks={(x,64):chunk(region,x,64) for x in (64,65,68,69)}
        print(f'PHASE {phase}: data versions {sorted({c["DataVersion"] for c in chunks.values()})}; level.dat DataVersion={level.get("Data",{}).get("DataVersion")}; four FULL chunks; compression=zlib')
        print('level.dat Data keys:',','.join(sorted(level.get('Data',{}))))
        for label in labels:
            cells={}
            for row in a.read(trace).decode('utf-8-sig').splitlines():
                _,_,kind,detail=row.split('\t',3)
                if kind not in ('STORAGE_CELL','PROJECTION_CELL'):continue
                lab,dim,x,y,z,fp=detail.split(';')
                if lab!=label:continue
                need(dim=='minecraft:overworld','dimension');key=tuple(map(int,(x,y,z)));need(key not in cells,'duplicate cell');cells[key]=base64.b64decode(fp,validate=True).decode()
            need(len(cells)==252,'sample count')
            diffs=[]
            for (x,y,z),expected in cells.items():
                actual=block(chunks[(x//16,z//16)],x,y,z)
                if actual!=expected:diffs.append(((x,y,z),expected,actual))
            need(not diffs, f'{label} differs: {diffs[:8]}')
            print(f'{label}: 252/252 raw region cells match; '+str(dict(Counter(cells.values()))))
if __name__=='__main__':
    check(sys.argv[1],1,['REFERENCE_OPEN','REFERENCE_BASELINE','SAME_SESSION_BASELINE','ABA_BASELINE'])
    check(sys.argv[2],2,['LIVE_BLOCKED','ABSENT_BLOCKED','LIVE_BLOCKED_REJOIN','LIVE_PROJECTED_BLOCKER','ABSENT_PROJECTED_BLOCKER','REJOIN_PROJECTED_BLOCKER'])
    print('RAW_REGION_TERMINAL_PASS; 2520 comparisons, 1008 unique cell/phase pairs; no persistence provenance or runtime authority claim')

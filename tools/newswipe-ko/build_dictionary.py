import argparse,gzip,hashlib,io,math,pathlib,struct,zipfile,zlib

def decode(raw):
    if raw[:1]==b'x': raw=zlib.decompress(raw)
    f=io.BytesIO(raw)
    magic,n,size=struct.unpack('<4sII',f.read(12))
    if not 0<n<=1000000: raise ValueError('invalid count')
    if magic==b'NSD1':
        prev=''
        for _ in range(n):
            common,tail,score=struct.unpack('BBB',f.read(3))
            assert common<=len(prev)
            prev=prev[:common]+f.read(tail*2).decode('utf-16le')
            yield prev,score
    elif magic==b'NSD2':
        mode=f.read(1)[0]
        if mode&128:
            p=f.read(1)[0] or 256
            pairs=[tuple(f.read(2)) for _ in range(p)]
            lengths=[pairs[i] for i in f.read(n)]
        else: lengths=list(zip(f.read(n),f.read(n)))
        scores=f.read(n)
        mode &=127
        if mode==2:
            m,k=struct.unpack('<HB',f.read(3))
            k=k or 256
            table=f.read(m*2).decode('utf-16le')
            b=f.read(struct.unpack('<I',f.read(4))[0])
            pos=0
            letters=[]
            for _ in range(size):
                r=b[pos]; pos+=1
                if r>=k:
                    r=k+(r-k)*256+b[pos]; pos+=1
                letters.append(table[r])
            assert pos==len(b)
            text=''.join(letters)
        elif mode in (0,1):
            b=f.read(size*2)
            if mode==1: b=bytes(v for pair in zip(b[:size],b[size:]) for v in pair)
            text=b.decode('utf-16le')
        else: raise ValueError('unknown layout')
        pos,prev=0,''
        for (common,tail),score in zip(lengths,scores):
            assert common<=len(prev)
            prev=prev[:common]+text[pos:pos+tail]
            pos+=tail
            yield prev,score
        assert pos==size
    else: raise ValueError('unknown dictionary')
    assert f.read()==b''

def fingerprint(words):
    h=0xcbf29ce484222325
    for w,score in sorted(words.items()):
        for b in w.encode('utf-16be')+bytes([score,0]):
            h=((h^b)*0x100000001b3)&0xffffffffffffffff
    return h

def varint(f):
    result=0
    for shift in range(0,32,7):
        b=f.read(1)[0]
        result|=(b&127)<<shift
        if not b&128: return result
    raise ValueError('varint')

def context(source,words,output,limit):
    with zipfile.ZipFile(source) as z:
        entries=list(decode(z.read('dict_ko.bin')))
        f=io.BytesIO(z.read('dict_ko_next.bin'))
        magic,n,top,bottom,groups,pairs=struct.unpack('<4sIffII',f.read(24))
        if magic!=b'NSN1' or n!=len(entries) or not 0<=pairs<=1000000: raise ValueError('context source mismatch')
        table={w:i for i,w in enumerate(sorted(words))}
        ids=[table.get(w,-1) for w,_ in entries]
        unpacked=[]
        head=0
        for _ in range(groups):
            head+=varint(f)
            lam=f.read(1)[0]/255
            count=varint(f)
            tail=0
            for _ in range(count):
                tail+=varint(f)
                unpacked.append((head,tail,lam))
        q=f.read(pairs)
        assert len(unpacked)==len(q)==pairs and not f.read()
        def unigram(score):
            return max(math.expm1(bottom+(max(score,1)-1)*(top-bottom)/254),.01)/1e6
        ranked=[]
        for (h,t,lam),quant in zip(unpacked,q):
            a,b=ids[h],ids[t]
            if a<0 or b<0: continue
            prob=math.exp(-quant/4)
            u=unigram(entries[t][1])
            gain=math.log(max(1,(lam*prob+(1-lam)*u)/u))
            if gain<1 or lam<.05: continue
            value=max(1,min(255,round(gain/8*255)))
            importance=unigram(entries[h][1])*lam*prob*gain
            ranked.append((importance,a,b,value))
        selected=sorted((a,b,v) for _,a,b,v in sorted(ranked,reverse=True)[:limit])
        with output.open('wb') as target,gzip.GzipFile(fileobj=target,mode='wb',filename='',mtime=0) as out:
            out.write(b'S3C1'+struct.pack('>IQI',len(words),fingerprint(words),len(selected)))
            for a,b,v in selected: out.write(struct.pack('>IIB',a,b,v))
        print(len(selected),'context pairs; bytes',output.stat().st_size,'sha256',hashlib.sha256(output.read_bytes()).hexdigest())

def main():
    p=argparse.ArgumentParser(description='Convert pinned NewSwipe NSD1/NSD2 data into S3K1; see asset NOTICE.')
    p.add_argument('source',type=pathlib.Path)
    p.add_argument('output',type=pathlib.Path)
    p.add_argument('--limit',type=int,default=50000,choices=(50000,80000))
    p.add_argument('--context-source',type=pathlib.Path)
    p.add_argument('--context-output',type=pathlib.Path)
    p.add_argument('--max-pairs',type=int,default=30000,choices=(30000,60000))
    p.add_argument('--known-output',type=pathlib.Path)
    p.add_argument('--known-source',type=pathlib.Path)
    a=p.parse_args()
    raw=a.source.read_bytes()
    print('source sha256',hashlib.sha256(raw).hexdigest())
    if a.source.suffix=='.zip':
        with zipfile.ZipFile(io.BytesIO(raw)) as z:
            name,=[n for n in z.namelist() if n.endswith('/dict_ko.bin') or n=='dict_ko.bin']
            raw=z.read(name)
    words={w:s for w,s in decode(raw) if 1<=len(w)<=24 and all(0xac00<=ord(c)<=0xd7a3 for c in w)}
    words=dict(sorted(words.items(),key=lambda e:(-e[1],e[0]))[:a.limit])
    a.output.parent.mkdir(parents=True,exist_ok=True)
    with a.output.open('wb') as target,gzip.GzipFile(fileobj=target,mode='wb',filename='',mtime=0) as out:
        out.write(b'S3K1'+struct.pack('>I',len(words)))
        for w,s in sorted(words.items()):
            out.write(bytes([len(w),s])+w.encode('utf-16be'))
    print(len(words),'words; bytes',a.output.stat().st_size,'sha256',hashlib.sha256(a.output.read_bytes()).hexdigest())
    if a.context_output:
        if not a.context_source: raise ValueError('context source required')
        context(a.context_source,words,a.context_output,a.max_pairs)
    if a.known_output:
        source=a.known_source or a.source
        if source.suffix=='.zip':
            with zipfile.ZipFile(source) as z: known=z.read('dict_ko_known.bin')
        else: known=source.read_bytes()
        if known[:1]==b'x': known=zlib.decompress(known)
        assert known[:4] in (b'NSK1',b'NSK2')
        a.known_output.write_bytes(known)
        print('known bytes',len(known),'sha256',hashlib.sha256(known).hexdigest())
if __name__=='__main__': main()

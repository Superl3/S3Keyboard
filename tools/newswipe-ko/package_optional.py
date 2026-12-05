"""Package a converted S3 Korean dictionary outside the application assets."""
import argparse
import hashlib
import json
from pathlib import Path
import zipfile

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("converted",type=Path)
    p.add_argument("output",type=Path)
    p.add_argument("--notices",type=Path,default=Path("app/src/main/assets/newswipe-ko"))
    a=p.parse_args()
    names=("base.s3k.gz","context.s3c.gz","known.bin")
    entries={name:(a.converted/name).read_bytes() for name in names}
    manifest={"format":"S3KoreanPack1","upstream":"TechTree-Alt/NewSwipe@0ce7030ea4baa639dc837f86e16611e10838bf43",
              "source_zip_sha256":"5e16357d602409354ff199f24800f1e0b271f3c54702f7fc6a5916de63410252",
              "license":"CC-BY-4.0; upstream code/authored components Apache-2.0",
              "files":{n:{"sha256":hashlib.sha256(v).hexdigest(),"bytes":len(v)} for n,v in entries.items()}}
    entries["manifest.json"]=(json.dumps(manifest,sort_keys=True,indent=2)+"\n").encode("utf-8")
    for name in ("NOTICE.txt","APACHE-2.0.txt","UPSTREAM-KO-PACK-LICENSE.txt"):
        entries[name]=(a.notices/name).read_bytes()
    a.output.parent.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(a.output,"w",compression=zipfile.ZIP_DEFLATED,compresslevel=9) as z:
        for name,data in sorted(entries.items()):
            info=zipfile.ZipInfo(name,date_time=(1980,1,1,0,0,0))
            info.compress_type=zipfile.ZIP_DEFLATED
            z.writestr(info,data,compresslevel=9)
    print("pack",a.output.stat().st_size,hashlib.sha256(a.output.read_bytes()).hexdigest())

if __name__=="__main__": main()

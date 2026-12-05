package com.superl3.s3keyboard;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/** Immutable compact, dictionary-bound contextual association scores, not a sentence generator. */
final class KoreanContextModel {
    private final long[] keys;
    private final byte[] weights;
    private KoreanContextModel(long[] keys,byte[] weights){this.keys=keys;this.weights=weights;}
    static KoreanContextModel load(InputStream input,KoreanDictionary dictionary) throws IOException {
        try(InputStream owned=input;DataInputStream in=new DataInputStream(new GZIPInputStream(owned))) {
            if(in.readInt()!=0x53334331||in.readInt()!=dictionary.size()||in.readLong()!=dictionary.fingerprint)
                throw new IOException("context dictionary mismatch");
            int n=in.readInt();
            if(n<0||n>60000)throw new IOException("context count");
            long[] keys=new long[n];byte[] weights=new byte[n];
            for(int i=0;i<n;i++) {
                int a=in.readInt(),b=in.readInt();int w=in.readUnsignedByte();
                if(a<0||a>=dictionary.size()||b<0||b>=dictionary.size()||w==0)
                    throw new IOException("context pair");
                keys[i]=((long)a<<32)|(b&0xffffffffL);weights[i]=(byte)w;
                if(i>0&&keys[i]<=keys[i-1])throw new IOException("context ordering");
            }
            if(in.read()!=-1)throw new IOException("context trailing data");
            return new KoreanContextModel(keys,weights);
        }
    }
    double bonus(int a,int b) {
        if(a<0||b<0)return 0;
        int at=Arrays.binarySearch(keys,((long)a<<32)|(b&0xffffffffL));
        return at<0?0:(weights[at]&255)/255.0*.12;
    }
    int size(){return keys.length;}
}

package com.superl3.s3keyboard;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Compact immutable sorted dictionary; loaded only by a correction worker. */
final class KoreanDictionary {
    static final int MAX_WORDS=80000, MAX_LETTERS=120;
    final String[] words;
    final byte[] scores;
    final char[][] letters;
    final long[] masks;
    final int[][] byLength;
    final long fingerprint;
    private KoreanDictionary(String[] words,byte[] scores) throws IOException {
        this.words=words;this.scores=scores;
        letters=new char[words.length][];masks=new long[words.length];
        int[] counts=new int[MAX_LETTERS+1];
        long hash=0xcbf29ce484222325L;
        for(int i=0;i<words.length;i++) {
            if((i&511)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            for(int k=0;k<words[i].length();k++) {
                char c=words[i].charAt(k);
                hash=(hash^(c>>>8))*0x100000001b3L;
                hash=(hash^(c&255))*0x100000001b3L;
            }
            hash=(hash^(scores[i]&255))*0x100000001b3L;
            hash=hash*0x100000001b3L;
            letters[i]=KoreanTypoModel.letters(words[i]);
            masks[i]=KoreanTypoModel.mask(letters[i]);
            counts[letters[i].length]++;
        }
        fingerprint=hash;
        byLength=new int[counts.length][];
        for(int i=0;i<counts.length;i++)byLength[i]=new int[counts[i]];
        Arrays.fill(counts,0);
        for(int i=0;i<words.length;i++) {
            int len=letters[i].length;byLength[len][counts[len]++]=i;
        }
    }
    static KoreanDictionary load(InputStream input) throws IOException {
        try(InputStream owned=input;DataInputStream in=new DataInputStream(new GZIPInputStream(owned))) {
            if(in.readInt()!=0x53334b31)throw new IOException("S3K1 magic");
            int count=in.readInt();
            if(count<=0||count>MAX_WORDS)throw new IOException("dictionary count");
            String[] words=new String[count];byte[] scores=new byte[count];
            for(int i=0;i<count;i++) {
                if((i&511)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                int len=in.readUnsignedByte();scores[i]=in.readByte();
                if(len==0||len>24)throw new IOException("dictionary word length");
                char[] word=new char[len];
                for(int k=0;k<len;k++) {
                    word[k]=in.readChar();
                    if(!KoreanTypoModel.syllable(word[k]))throw new IOException("non-Hangul");
                }
                words[i]=new String(word);
                if(i>0&&words[i-1].compareTo(words[i])>=0)throw new IOException("dictionary ordering");
            }
            if(in.read()!=-1)throw new IOException("dictionary trailing data");
            return new KoreanDictionary(words,scores);
        }
    }
    int id(String word){return Arrays.binarySearch(words,word);}
    int score(String word) {
        int id=id(word);
        return id<0?-1:scores[id]&255;
    }
    boolean contains(String word){return score(word)>=0;}
    int size(){return words.length;}
    /** A lower-bound pruning filter; cost floor .32 for substitution and .65 for gaps. */
    List<Integer> nearby(char[] query,float limit) {
        List<Integer> out=new ArrayList<>();
        long mask=KoreanTypoModel.mask(query);
        int d=(int)(limit/.65f), missing=(int)(limit/.32f);
        for(int l=Math.max(1,query.length-d);l<=Math.min(MAX_LETTERS,query.length+d);l++)
            for(int id:byLength[l])
                if(Math.max(Long.bitCount(mask&~masks[id]),Long.bitCount(masks[id]&~mask))<=missing)
                    out.add(id);
        return out;
    }
}

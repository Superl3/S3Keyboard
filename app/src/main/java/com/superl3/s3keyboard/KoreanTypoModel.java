package com.superl3.s3keyboard;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Immutable physical-key cost snapshot; never retains a view or mutable layout. */
final class KoreanTypoModel {
    private static final String L = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    private static final String V = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    private static final String T = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";
    private static final String[] COMPOUND = {
        "ㅘㅗㅏ","ㅙㅗㅐ","ㅚㅗㅣ","ㅝㅜㅓ","ㅞㅜㅔ","ㅟㅜㅣ","ㅢㅡㅣ",
        "ㄳㄱㅅ","ㄵㄴㅈ","ㄶㄴㅎ","ㄺㄹㄱ","ㄻㄹㅁ","ㄼㄹㅂ","ㄽㄹㅅ",
        "ㄾㄹㅌ","ㄿㄹㅍ","ㅀㄹㅎ","ㅄㅂㅅ"
    };
    private static final int N = 51;
    private final float[][] costs;
    private static final class Key {
        final char value; final float x, y; final int dir;
        Key(char value, float x, float y, int dir) {
            this.value=value; this.x=x; this.y=y; this.dir=dir;
        }
    }
    private KoreanTypoModel(List<Key> keys) {
        costs = new float[N][N];
        for (int i=0;i<N;i++) for(int j=0;j<N;j++)
            costs[i][j]=i==j?0f:1.20f;
        for(Key a:keys) for(Key b:keys) {
            float dx=a.x-b.x, dy=a.y-b.y;
            float dist=(float)Math.sqrt(dx*dx+dy*dy);
            float cost=dist<.01f ? directionCost(a.dir,b.dir)
                    : dist<=1.15f ? .60f : dist<=1.55f ? .78f : 1.20f;
            int i=a.value-'ㄱ',j=b.value-'ㄱ';
            if(i>=0&&i<N&&j>=0&&j<N) costs[i][j]=Math.min(costs[i][j],cost);
        }
        // Phonological confusions remain possible, but do not masquerade as adjacency.
        for(String pair:new String[]{"ㅐㅔ","ㅒㅖ","ㄱㄲ","ㄷㄸ","ㅂㅃ","ㅅㅆ","ㅈㅉ"})
            set(pair.charAt(0),pair.charAt(1),.83f);
    }
    private void set(char a,char b,float value) {
        int i=a-'ㄱ',j=b-'ㄱ';
        costs[i][j]=costs[j][i]=Math.min(costs[i][j],value);
    }
    private static float directionCost(int a,int b) {
        if(a==b)return .32f;
        if(a==0||b==0)return .38f;
        return (a==1&&b==2||a==2&&b==1||a==3&&b==4||a==4&&b==3)?.68f:.47f;
    }
    /** Use the S3 factory's real rows, including user-provided physical mapping, off the IME thread. */
    static KoreanTypoModel fromRows(List<KeyboardRow> rows) {
        List<Key> keys=new ArrayList<>();
        int r=0;
        for(KeyboardRow row:rows) {
            float x=0;
            // Row width normalized to the smallest regular Hangul key.
            int unit=Integer.MAX_VALUE;
            for(GestureKey k:row.keys)
                if(hasJamo(k)) unit=Math.min(unit,k.widthUnits);
            if(unit==Integer.MAX_VALUE)continue;
            int total=0;
            for(GestureKey k:row.keys)total+=k.widthUnits;
            x=Math.max(0,row.baseUnits-total)/(2f*unit);
            for(GestureKey k:row.keys) {
                float w=(float)k.widthUnits/unit;
                String[] values={k.tap,k.upSlide,k.downSlide,k.leftSlide,k.rightSlide};
                for(int d=0;d<values.length;d++) {
                    String s=values[d];
                    if(s==null)continue;
                    if(s.equals(KeyboardCommands.CMD_DINGUL_CENTER_VOWEL))s="ㅣ";
                    if(s.equals(KeyboardCommands.CMD_DINGUL_WIDE_VOWEL)) {
                        s="ㅡ";
                        keys.add(new Key('ㅒ',x+w/2,r,d));
                        keys.add(new Key('ㅖ',x+w/2,r,d));
                    }
                    if(s.length()==1&&isJamo(s.charAt(0)))
                        keys.add(new Key(s.charAt(0),x+w/2,r,d));
                }
                x+=w;
            }
            r++;
        }
        return new KoreanTypoModel(keys);
    }
    private static boolean hasJamo(GestureKey k) {
        for(String s:new String[]{k.tap,k.upSlide,k.downSlide,k.leftSlide,k.rightSlide})
            if(s!=null&&s.length()==1&&isJamo(s.charAt(0)))return true;
        return false;
    }
    static KoreanTypoModel qwerty() {
        return fromRows(KeyboardLayoutFactory.build(
                KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.HANGUL),
                KeyboardSurface.NORMAL,KeyboardLayoutProfiles.defaults().withHangulLayout(KeyboardLayoutProfile.QWERTY)));
    }
    static KoreanTypoModel dingul() {
        return fromRows(KeyboardLayoutFactory.build(
                KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.HANGUL),
                KeyboardSurface.NORMAL,KeyboardLayoutProfiles.defaults().withHangulLayout(KeyboardLayoutProfile.DINGUL)));
    }
    float substitute(char a,char b) {
        if(a==b)return 0;
        return isJamo(a)&&isJamo(b)?costs[a-'ㄱ'][b-'ㄱ']:1.2f;
    }
    static boolean isJamo(char c){return c>='ㄱ'&&c<='ㅣ';}
    static boolean syllable(char c){return c>=0xac00&&c<=0xd7a3;}
    static boolean korean(String s) {
        if(s.isEmpty()||s.length()>24)return false;
        boolean syllable=false,vowel=false,consonant=false;
        for(char c:s.toCharArray()) {
            if(syllable(c))syllable=true;
            else if(!isJamo(c))return false;
            else if(c>='ㅏ')vowel=true;else consonant=true;
        }
        return syllable||wordHasSeparatedLetters(s,vowel,consonant);
    }
    private static boolean wordHasSeparatedLetters(String s,boolean vowel,boolean consonant){return s.length()>=3&&vowel&&consonant;}
    static boolean broken(String s) {
        for(char c:s.toCharArray())if(isJamo(c))return true;
        return false;
    }
    static int finalIndex(char c){return syllable(c)?(c-0xac00)%28:0;}
    static char compose(int lead,int vowel,int tail){return (char)(0xac00+lead*588+vowel*28+tail);}
    static char[] letters(String word) {
        StringBuilder out=new StringBuilder(word.length()*3);
        for(char c:Normalizer.normalize(word,Normalizer.Form.NFC).toCharArray()) {
            if(syllable(c)) {
                int s=c-0xac00;
                out.append(L.charAt(s/588));
                expand(out,V.charAt(s%588/28));
                if(s%28!=0)expand(out,T.charAt(s%28));
            } else {
                if(c>=0x1100&&c<=0x1112)c=L.charAt(c-0x1100);
                else if(c>=0x1161&&c<=0x1175)c=V.charAt(c-0x1161);
                else if(c>=0x11a8&&c<=0x11c2)c=T.charAt(c-0x11a7);
                expand(out,c);
            }
        }
        return out.toString().toCharArray();
    }
    private static void expand(StringBuilder b,char c) {
        for(String pair:COMPOUND)if(pair.charAt(0)==c){b.append(pair,1,3);return;}
        b.append(c);
    }
    static long mask(char[] a) {
        long m=0;for(char c:a)if(isJamo(c))m|=1L<<(c-'ㄱ');return m;
    }
    /** Weighted optimal-string-alignment distance, including adjacent transposition. */
    float distance(char[] a,char[] b,float limit, float[][] scratch) {
        if(Math.abs(a.length-b.length)*.65f>limit)return Float.POSITIVE_INFINITY;
        float[] prev2=scratch[0],prev=scratch[1],cur=scratch[2];
        int band=(int)Math.floor((limit+.0001f)/.65f);
        Arrays.fill(prev,0,b.length+1,Float.POSITIVE_INFINITY);
        prev[0]=0;
        for(int j=1;j<=Math.min(b.length,band);j++)prev[j]=prev[j-1]+gap(b,j);
        for(int i=1;i<=a.length;i++) {
            Arrays.fill(cur,0,b.length+1,Float.POSITIVE_INFINITY);
            if(i<=band)cur[0]=prev[0]+gap(a,i);
            for(int j=Math.max(1,i-band);j<=Math.min(b.length,i+band);j++) {
                float v=Math.min(prev[j]+gap(a,i),cur[j-1]+gap(b,j));
                v=Math.min(v,prev[j-1]+substitute(a[i-1],b[j-1]));
                if(i>1&&j>1&&a[i-1]==b[j-2]&&a[i-2]==b[j-1])
                    v=Math.min(v,prev2[j-2]+.72f);
                cur[j]=v;
            }
            float[] tmp=prev2;prev2=prev;prev=cur;cur=tmp;
        }
        return prev[b.length];
    }
    private static float gap(char[] a,int at) {
        return at>1&&a[at-1]==a[at-2]?.65f:.95f;
    }
}

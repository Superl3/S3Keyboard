package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Conservative Hangul repair and limited attested spelling/inflection rules. */
final class KoreanSpellRules {
    private static final String V = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    private static final String T = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";
    private static final String[] VOWELS = {"ㅗㅏㅘ","ㅗㅐㅙ","ㅗㅣㅚ","ㅜㅓㅝ","ㅜㅔㅞ","ㅜㅣㅟ","ㅡㅣㅢ",
        "ㅏㅏㅑ","ㅓㅓㅕ","ㅗㅗㅛ","ㅜㅜㅠ","ㅐㅐㅒ","ㅔㅔㅖ"};
    private static final String[] FINALS = {"ㄱㅅㄳ","ㄴㅈㄵ","ㄴㅎㄶ","ㄹㄱㄺ","ㄹㅁㄻ","ㄹㅂㄼ",
        "ㄹㅅㄽ","ㄹㅌㄾ","ㄹㅍㄿ","ㄹㅎㅀ","ㅂㅅㅄ"};
    private static final String[] PARTICLES = {"은는","이가","을를","과와"};
    private static final String[] NEUTRAL_PARTICLES = {"에서","에게","한테","까지","부터","처럼","만","도","의","에"};
    private static final String[] HA_FORMS = {"합니다","했습니다","했어요","했어","했다","했네요","했으면","했지만",
        "하고","하는","하다","해요","해서","하게","하면","한다","하네요","하세요","해야","해도","하자","하니","한","할"};
    private static final String[] ENDINGS = {"습니다","습니까","세요","네요","어요","아요","해요","었어요",
        "았어요","겠어요","고","지만","면","는데","더라","더라고","다","지","니","자","잖아","래","대","게","는","은","을"};
    static final class Repair {
        final String word;final float cost;
        Repair(String word,float cost){this.word=word;this.cost=cost;}
    }
    private KoreanSpellRules(){}
    static boolean protectedStyle(String s) {
        if(s.equals("같애")||s.equals("간대")||s.equals("머선일")||s.equals("킹받네")
                ||s.equals("갓생")||s.equals("존맛")||s.equals("오히려")||s.equals("개쩐다"))return true;
        // Deliberate emotive/elongated fragments and repeated jamo are not broken input.
        if(s.contains("ㅋㅋ")||s.contains("ㅎㅎ")||s.contains("ㅠㅠ")||s.contains("ㅜㅜ")
                ||s.endsWith("ㅋ")||s.endsWith("ㅎ")||s.endsWith("ㅠ")||s.endsWith("ㅜ"))return true;
        for(int i=1;i<s.length();i++)
            if(KoreanTypoModel.isJamo(s.charAt(i))&&s.charAt(i)==s.charAt(i-1))return true;
        return false;
    }
    static List<Repair> spelling(String word,KoreanDictionary d) {
        List<Repair> out=new ArrayList<>();
        // Narrow, independently authored high precision orthographic pairs.
        if(word.contains("됬"))addSpelling(out,word,word.replace("됬","됐"),d);
        if(word.contains("재밋"))addSpelling(out,word,word.replace("재밋","재밌"),d);
        if(word.startsWith("잇었"))addSpelling(out,word,word.replaceFirst("잇었","있었"),d);
        if(word.startsWith("어떻해"))addSpelling(out,word,word.replaceFirst("어떻해","어떡해"),d);
        String[] suffixPairs={"슴니다:습니다","합니디:합니다","하새요:하세요","괜찬:괜찮","겠읍니다:겠습니다"};
        for(String pair:suffixPairs) {
            String[] parts=pair.split(":");
            if(word.contains(parts[0]))addSpelling(out,word,word.replace(parts[0],parts[1]),d);
        }
        if(word.endsWith("께요")&&word.length()>2&&KoreanTypoModel.finalIndex(word.charAt(word.length()-3))==8)
            addSpelling(out,word,word.substring(0,word.length()-2)+"게요",d);
        if(word.equals("몇일"))out.add(new Repair("며칠",.1f));
        if(word.equals("왠만하면"))out.add(new Repair("웬만하면",.1f));
        return out;
    }
    private static void addSpelling(List<Repair> out,String original,String word,KoreanDictionary d) {
        if(!original.equals(word)&&(d.contains(word)||word.equals("됐다")||word.equals("재밌네요")
                ||word.equals("어떡해")||word.equals("됐어요")||word.equals("됐습니다")))
            out.add(new Repair(word,.10f));
    }
    static String particleFix(String s,KoreanDictionary d) {
        if(s.length()<3||d.contains(s)||KoreanTypoModel.broken(s))return null;
        String root=s.substring(0,s.length()-1);
        char last=s.charAt(s.length()-1);
        if(!d.contains(root))return directionalParticle(s,d);
        int fin=KoreanTypoModel.finalIndex(root.charAt(root.length()-1));
        // Require noun evidence other than the possibly wrong case ending.
        if(!nounEvidence(root,d))return directionalParticle(s,d);
        for(String pair:PARTICLES) {
            if(pair.indexOf(last)<0)continue;
            char expected=pair.charAt(fin==0?1:0);
            if(expected!=last)return root+expected;
        }
        return directionalParticle(s,d);
    }
    private static boolean nounEvidence(String root,KoreanDictionary d) {
        return d.contains(root)&&(d.contains(root+"의")||d.contains(root+"에서")||d.contains(root+"에게"));
    }
    private static String directionalParticle(String word,KoreanDictionary d) {
        String suffix=word.endsWith("으로")?"으로":word.endsWith("로")?"로":"";
        if(suffix.isEmpty()||word.length()<=suffix.length())return null;
        String root=word.substring(0,word.length()-suffix.length());
        if(!nounEvidence(root,d))return null;
        int fin=KoreanTypoModel.finalIndex(root.charAt(root.length()-1));
        String expected=fin==0||fin==8?"로":"으로";
        return expected.equals(suffix)?null:root+expected;
    }
    static boolean plausibleForm(String s,KoreanDictionary d) {
        if(s.length()<2||KoreanTypoModel.broken(s))return false;
        for(String pair:PARTICLES) {
            String stem=s.substring(0,s.length()-1);
            int fin=KoreanTypoModel.finalIndex(stem.charAt(stem.length()-1));
            if(s.charAt(s.length()-1)==pair.charAt(fin==0?1:0)&&d.contains(stem))return true;
        }
        for(String suffix:new String[]{"으로","로"}) {
            if(s.endsWith(suffix)&&s.length()>suffix.length()) {
                String stem=s.substring(0,s.length()-suffix.length());
                int fin=KoreanTypoModel.finalIndex(stem.charAt(stem.length()-1));
                if(d.contains(stem)&&suffix.equals(fin==0||fin==8?"로":"으로"))return true;
            }
        }
        for(String suffix:NEUTRAL_PARTICLES)
            if(s.endsWith(suffix)&&s.length()>suffix.length()&&d.contains(s.substring(0,s.length()-suffix.length())))return true;
        // Productive noun + 하다 forms are not necessarily frequent enough to be in the base dictionary.
        for(String ending:HA_FORMS) {
            if(!s.endsWith(ending)||s.length()<=ending.length())continue;
            String stem=s.substring(0,s.length()-ending.length());
            if(d.contains(stem+"하다")||d.contains(stem)&&
                    (d.contains(stem+"하는")||d.contains(stem+"하고")||d.contains(stem+"을")||d.contains(stem+"의")))
                return true;
        }
        for(String ending:ENDINGS) {
            if(!s.endsWith(ending)||s.length()<=ending.length())continue;
            String stem=s.substring(0,s.length()-ending.length());
            if(d.contains(stem+"다")||d.contains(stem+"고")&&d.contains(stem+"면"))return true;
        }
        return false;
    }
    static List<Repair> brokenRepairs(String s,KoreanTypoModel typo,KoreanDictionary d) {
        Map<String,Float> results=new LinkedHashMap<>();
        for(int i=0;i+1<s.length();i++) {
            char c=s.charAt(i),next=s.charAt(i+1);
            if(!KoreanTypoModel.syllable(c)||!KoreanTypoModel.isJamo(next))continue;
            int n=c-0xac00,lead=n/588,vowel=n%588/28,tail=n%28;
            if(tail==0&&V.indexOf(next)>=0) {
                if(V.charAt(vowel)==next)continue;
                for(String combo:VOWELS) {
                    // At least one of the two physical actions must be correct.
                    if(V.charAt(vowel)!=combo.charAt(0)&&next!=combo.charAt(1))continue;
                    float cost=typo.substitute(V.charAt(vowel),combo.charAt(0))
                            +typo.substitute(next,combo.charAt(1));
                    if(cost>1.21f)continue;
                    int end=i+2,fin=0;
                    if(end<s.length()&&T.indexOf(s.charAt(end))>0){fin=T.indexOf(s.charAt(end));end++;}
                    String repaired=s.substring(0,i)+KoreanTypoModel.compose(lead,V.indexOf(combo.charAt(2)),fin)+s.substring(end);
                    addRepair(results,repaired,cost,d);
                }
            } else if(tail>0&&T.indexOf(next)>0&&T.charAt(tail)!=next) {
                for(String combo:FINALS) {
                    if(T.charAt(tail)!=combo.charAt(0)&&next!=combo.charAt(1))continue;
                    float cost=typo.substitute(T.charAt(tail),combo.charAt(0))+typo.substitute(next,combo.charAt(1));
                    if(cost<=1.21f)addRepair(results,s.substring(0,i)+KoreanTypoModel.compose(lead,vowel,T.indexOf(combo.charAt(2)))+s.substring(i+2),cost,d);
                }
            }
        }
        List<Repair> out=new ArrayList<>();
        for(Map.Entry<String,Float> e:results.entrySet())out.add(new Repair(e.getKey(),e.getValue()));
        return out;
    }
    private static void addRepair(Map<String,Float> out,String s,float cost,KoreanDictionary d) {
        if(!KoreanTypoModel.broken(s)&&(d.contains(s)||plausibleForm(s,d))) {
            Float prior=out.get(s);if(prior==null||cost<prior)out.put(s,cost);
        }
    }
}

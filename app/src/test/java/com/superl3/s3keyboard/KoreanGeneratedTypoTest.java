package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

/** Reproducible physical-key mutation, using S3 factory values and its actual automata. */
public final class KoreanGeneratedTypoTest {
    private static final String[] WORDS={"안녕하세요","감사합니다","고맙습니다","반갑습니다","사랑합니다","기다려요",
            "좋아합니다","생각합니다","오늘부터","내일모레","전화번호","점심시간","회의시간","학교에서","친구에게",
            "자전거","컴퓨터","키보드","프로그램","맛있어요","행복하세요","편안하게","공부합니다","여행가요",
            "준비합니다","조심하세요","도착했어요","출발합니다","문제없어요","보고싶어요","필요합니다","약속했어요",
            "축하합니다","설명합니다","결정했어요","정리합니다","사용합니다","확인합니다","기억합니다","지금부터"};
    private static final String[] PRESERVE={"이준호","박지민","김서연","송도","판교","세종시","제주도","우분투","리눅스",
            "도커","쿠버네티스","파이썬","타입스크립트","디버깅","딥러닝","텐서플로","깃허브","오픈소스","그래픽카드",
            "프레임버퍼","초개인화","몰입형","메타버스","스레드","캐싱","디바운스","헤드셋","갤럭시","마운자로","오픈엑스알",
            "갓생","존맛","킹받네","머선일","같애","간대","헐ㅋㅋ","짱이네","오키","그랬구나","그랬대","그렇구만",
            "무엇이든","친구에게","학교에서","가고","먹으니까","책으로","길로","영화처럼","개발하고","연구했어요",
            "안녕하세요","고맙습니다","정리합니다","기다려요","오히려","재밌네요","재밌어","괜찮아요"};
    private static final class Trial {
        final String type,typed,target;
        Trial(String type,String typed,String target){this.type=type;this.typed=typed;this.target=target;}
    }
    private static String compose(char[] letters) {
        HangulAutomata automata=new HangulAutomata();StringBuilder b=new StringBuilder();
        for(char c:letters)b.append(automata.input(c));
        return b.append(automata.flush()).toString();
    }
    private static List<Character> replacements(List<KeyboardRow> rows,char want,boolean dingul) {
        List<Character> out=new ArrayList<>();
        for(KeyboardRow row:rows)for(int k=0;k<row.keys.size();k++) {
            GestureKey key=row.keys.get(k);
            if(dingul) {
                String[] values={key.tap,key.upSlide,key.downSlide,key.leftSlide,key.rightSlide};
                if(!Arrays.asList(values).contains(String.valueOf(want)))continue;
                for(String v:values)add(out,want,v);
            } else if(String.valueOf(want).equals(key.tap)) {
                if(k>0)add(out,want,row.keys.get(k-1).tap);
                if(k+1<row.keys.size())add(out,want,row.keys.get(k+1).tap);
            }
        }
        return out;
    }
    private static void add(List<Character> out,char want,String v) {
        if(v!=null&&v.length()==1&&v.charAt(0)!=want&&KoreanTypoModel.isJamo(v.charAt(0))
                &&(v.charAt(0)>='ㅏ')==(want>='ㅏ')&&!out.contains(v.charAt(0)))out.add(v.charAt(0));
    }
    private static List<Trial> generate(boolean dingul) {
        List<KeyboardRow> rows=KeyboardLayoutFactory.build(KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.HANGUL),
                KeyboardSurface.NORMAL,KeyboardLayoutProfiles.defaults().withHangulLayout(dingul?KeyboardLayoutProfile.DINGUL:KeyboardLayoutProfile.QWERTY));
        Random random=new Random(20261205);List<Trial> trials=new ArrayList<>();
        for(String target:WORDS) {
            char[] original=KoreanTypoModel.letters(target);
            if(!compose(original).equals(target))continue;
            int offset=random.nextInt(original.length);
            for(int j=0;j<original.length;j++) {
                int i=(offset+j)%original.length;
                List<Character> variants=replacements(rows,original[i],dingul);
                if(variants.isEmpty())continue;
                char[] changed=original.clone();changed[i]=variants.get(random.nextInt(variants.size()));
                String typed=compose(changed);
                if(!typed.equals(target)){trials.add(new Trial(dingul?"direction":"adjacent",typed,target));break;}
            }
            int at=1+random.nextInt(original.length-2);
            char[] omitted=new char[original.length-1];System.arraycopy(original,0,omitted,0,at);
            System.arraycopy(original,at+1,omitted,at,omitted.length-at);
            char[] duplicated=new char[original.length+1];System.arraycopy(original,0,duplicated,0,at+1);
            System.arraycopy(original,at,duplicated,at+1,original.length-at);
            char[] swapped=original.clone();char c=swapped[at];swapped[at]=swapped[at+1];swapped[at+1]=c;
            for(Trial t:new Trial[]{new Trial("omission",compose(omitted),target),new Trial("duplicate",compose(duplicated),target),
                    new Trial("transpose",compose(swapped),target)})if(!t.typed.equals(target))trials.add(t);
        }
        return trials;
    }
    @Test public void generatedCasesAndIndependentPreservationReport() {
        for(boolean dingul:new boolean[]{true,false}) {
            List<Trial> trials=generate(dingul);assertTrue(trials.size()>100);
            String[] types={dingul?"direction":"adjacent","omission","duplicate","transpose"};
            try(KoreanCorrectionEngine e=KoreanCorrectionEngineTest.engine(dingul?KoreanTypoModel.dingul():KoreanTypoModel.qwerty())) {
                for(String type:types) {
                    int total=0,top=0,any=0;
                    for(Trial t:trials)if(t.type.equals(type)) {
                        total++;
                        KoreanCorrectionContract.Result r=e.suggest(KoreanCorrectionEngineTest.request(NextEditorSessionTest.normal(),t.typed),
                                NextLearningContract.Snapshot.EMPTY);
                        assertEquals(t.typed,r.request.original());assertTrue(r.candidates.size()<=8);
                        if(!r.candidates.isEmpty()&&r.candidates.get(0).replacement.equals(t.target))top++;
                        if(r.candidates.stream().anyMatch(c->c.replacement.equals(t.target)))any++;
                    }
                    assertTrue(total>20);
                    System.out.printf("A_GENERATED layout=%s type=%s top1=%d/%d top8=%d/%d%n",dingul?"dingul":"qwerty",type,top,total,any,total);
                }
                int offered=0;
                for(String word:PRESERVE) {
                    KoreanCorrectionContract.Result result=e.suggest(KoreanCorrectionEngineTest.request(NextEditorSessionTest.normal(),word),
                            NextLearningContract.Snapshot.EMPTY);
                    if(!result.candidates.isEmpty()) {
                        offered++;System.out.println("A_FALSE_OFFER "+word+" -> "+result.candidates.get(0).replacement);
                    }
                }
                System.out.printf("A_GENERATED_PRESERVE layout=%s offered=%d/%d%n",dingul?"dingul":"qwerty",offered,PRESERVE.length);
            }
        }
    }
}

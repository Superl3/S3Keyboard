package com.superl3.s3keyboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Scores are relative evidence, not calibrated probabilities. */
final class KoreanCandidateRanker {
    private final Map<String,KoreanCorrectionContract.Candidate> pool=new HashMap<>();
    private final String original,previous,next;
    private final NextLearningContract.Snapshot learning;
    private final KoreanDictionary dictionary;
    private final KoreanContextModel context;
    private final int previousId,nextId;
    KoreanCandidateRanker(KoreanCorrectionContract.Request req,NextLearningContract.Snapshot learning,KoreanDictionary dictionary,KoreanContextModel context) {
        this.dictionary=dictionary;this.context=context;
        original=req.original();
        this.learning=learning==null?NextLearningContract.Snapshot.EMPTY:learning;
        String text=req.input.text;
        int start=req.start-req.input.offset,end=req.end-req.input.offset;
        int p=start;while(p>0&&Character.isWhitespace(text.charAt(p-1)))p--;
        int a=p;while(a>0&&KoreanTypoModel.syllable(text.charAt(a-1)))a--;
        previous=text.substring(a,p);
        int q=end;while(q<text.length()&&Character.isWhitespace(text.charAt(q)))q++;
        int b=q;while(b<text.length()&&KoreanTypoModel.syllable(text.charAt(b)))b++;
        next=text.substring(q,b);
        previousId=dictionary.id(previous);nextId=dictionary.id(next);
    }
    void add(String word,double confidence,KoreanCorrectionContract.Source source) {
        if(word.equals(original)||learning.blocked.contains(word))return;
        Double learned=learning.scores.get(word);
        double score=confidence+contextBonus(word)+(learned==null?0:Math.min(.09,Math.log1p(learned)*.025));
        score=Math.max(0,Math.min(.999,score));
        KoreanCorrectionContract.Candidate old=pool.get(word);
        if(old==null||score>old.confidence)pool.put(word,new KoreanCorrectionContract.Candidate(word,score,source));
    }
    private double contextBonus(String word) {
        double corpus=0;
        if(context!=null) {
            int id=dictionary.id(word);
            corpus=Math.min(.16,context.bonus(previousId,id)+context.bonus(id,nextId));
        }
        // Small, authored conversational context hints, bounded to avoid overriding strong typo evidence.
        if(previous.equals("정말")&&(word.equals("괜찮아요")||word.equals("감사합니다")))return Math.max(corpus,.06);
        if(previous.equals("오늘")&&(word.equals("저녁")||word.equals("아침")))return Math.max(corpus,.06);
        if(previous.equals("너무")&&(word.startsWith("재밌")||word.startsWith("좋")||word.startsWith("힘들")))return Math.max(corpus,.06);
        if(next.equals("합니다")&&(word.endsWith("을")||word.endsWith("를")))return Math.max(corpus,.03);
        if(next.equals("있어요")&&(word.equals("하고")||word.equals("할")||word.equals("수")))return Math.max(corpus,.04);
        return corpus;
    }
    List<KoreanCorrectionContract.Candidate> finish() {
        List<KoreanCorrectionContract.Candidate> out=new ArrayList<>(pool.values());
        out.sort(Comparator.comparingDouble((KoreanCorrectionContract.Candidate c)->c.confidence).reversed()
                .thenComparing(c->c.replacement));
        if(out.size()>KoreanCorrectionContract.MAX_CANDIDATES)
            return new ArrayList<>(out.subList(0,KoreanCorrectionContract.MAX_CANDIDATES));
        return out;
    }
}

package com.superl3.s3keyboard;

import android.content.res.AssetManager;
import java.io.IOException;
import java.io.File;
import java.io.FilterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Candidate-only, worker-owned Korean engine; no editor, network, logging or implicit application. */
final class KoreanCorrectionEngine implements KoreanCorrectionContract.Engine, AutoCloseable {
    interface Loader {InputStream open() throws IOException;}
    interface Completion {void complete(long generation,KoreanCorrectionContract.Result result);}
    private final Loader loader;
    private final Loader knownLoader,contextLoader;
    private final KoreanTypoModel typo;
    private volatile KoreanDictionary dictionary;
    private volatile KoreanKnownWords known;
    private volatile KoreanContextModel context;
    private final Object loadLock=new Object();
    private boolean attempted;
    private volatile long generation;
    private volatile boolean closed;
    private FutureTask<Void> pending;
    private final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1),r->new Thread(r,"S3KoreanCorrection"));
    KoreanCorrectionEngine(Loader loader,Loader knownLoader,KoreanTypoModel typo) {
        this(loader,knownLoader,null,typo);
    }
    KoreanCorrectionEngine(Loader loader,Loader knownLoader,Loader contextLoader,KoreanTypoModel typo) {
        this.loader=loader;this.knownLoader=knownLoader;this.contextLoader=contextLoader;this.typo=typo;
        worker.allowCoreThreadTimeOut(true);
    }
    static KoreanCorrectionEngine bundled(AssetManager assets,KoreanTypoModel typo) {
        return new KoreanCorrectionEngine(()->assets.open("newswipe-ko/base.s3k.gz"),
                ()->assets.open("newswipe-ko/known.bin"),()->assets.open("newswipe-ko/context.s3c.gz"),typo);
    }
    /** Selected, immutable app-private pack file; opening and validation happen only on the worker. */
    static KoreanCorrectionEngine optionalPack(File pack,KoreanTypoModel typo) {
        return new KoreanCorrectionEngine(()->zipEntry(pack,"base.s3k.gz",1<<20),
                ()->zipEntry(pack,"known.bin",1<<20),
                ()->zipEntry(pack,"context.s3c.gz",1<<20),typo);
    }
    private static InputStream zipEntry(File pack,String name,int maxBytes) throws IOException {
        if(pack.length()<=0||pack.length()>4L*1024*1024)throw new IOException("pack size");
        ZipFile zip=new ZipFile(pack);
        try {
            ZipEntry entry=zip.getEntry(name);
            if(entry==null||entry.isDirectory()||entry.getSize()<=0||entry.getSize()>maxBytes)
                throw new IOException("pack entry");
            InputStream input=zip.getInputStream(entry);
            return new FilterInputStream(input) {
                @Override public void close() throws IOException {
                    try{super.close();}finally{zip.close();}
                }
            };
        } catch(IOException|RuntimeException e) {
            zip.close();throw e;
        }
    }
    /** A caller-owned verified optional pack can replace the base loader; no IO in constructor. */
    private KoreanDictionary load() {
        KoreanDictionary loaded=dictionary;
        if(loaded!=null||closed)return loaded;
        synchronized(loadLock) {
            if(closed)return null;
            if(!attempted) {
                if(Thread.currentThread().isInterrupted())return null;
                try {
                    KoreanDictionary d=KoreanDictionary.load(loader.open());
                    KoreanKnownWords k=null;
                    if(knownLoader!=null)try(InputStream in=knownLoader.open()){k=KoreanKnownWords.load(in);}
                    KoreanContextModel c=contextLoader==null?null:KoreanContextModel.load(contextLoader.open(),d);
                    // Publish only a complete, non-cancelled load. Never acquire the submit lock for IO.
                    synchronized(this) {
                        if(closed||Thread.currentThread().isInterrupted())return null;
                        known=k;context=c;dictionary=d;attempted=true;
                    }
                } catch(IOException|RuntimeException failure) {
                    if(!Thread.currentThread().isInterrupted())attempted=true;
                    return null;
                }
            }
            return dictionary;
        }
    }
    @Override public KoreanCorrectionContract.Result suggest(KoreanCorrectionContract.Request req,
                                                             NextLearningContract.Snapshot learning) {
        if(cancelled(req))return empty(req);
        String s=Normalizer.normalize(req.original(),Normalizer.Form.NFC);
        if(!KoreanTypoModel.korean(s)||KoreanSpellRules.protectedStyle(s))return empty(req);
        KoreanDictionary d=load();
        if(d==null||cancelled(req))return empty(req);
        NextLearningContract.Snapshot ls=learning==null?NextLearningContract.Snapshot.EMPTY:learning;
        if(ls.scores.containsKey(s)||ls.blocked.contains(s))return empty(req);
        KoreanCandidateRanker ranker=new KoreanCandidateRanker(req,ls,d,context);
        for(KoreanSpellRules.Repair r:KoreanSpellRules.spelling(s,d))
            ranker.add(r.word,.97,KoreanCorrectionContract.Source.SPELLING);
        boolean broken=KoreanTypoModel.broken(s);
        if(broken) {
            for(KoreanSpellRules.Repair r:KoreanSpellRules.brokenRepairs(s,typo,d))
                ranker.add(r.word,.95-r.cost*.13,KoreanCorrectionContract.Source.TYPO);
        } else {
            String particle=KoreanSpellRules.particleFix(s,d);
            if(particle!=null)ranker.add(particle,.83,KoreanCorrectionContract.Source.SPELLING);
            if(d.contains(s)||known!=null&&known.contains(s)||KoreanSpellRules.plausibleForm(s,d)
                    ||s.length()<3) return finish(req,ranker);
        }
        // Unknown, fully composed text is deliberately conservative. Broken text has wider search.
        char[] a=KoreanTypoModel.letters(s);
        float limit=broken?1.65f:s.length()>=4?1.20f:1.04f;
        float[][] scratch=new float[3][KoreanDictionary.MAX_LETTERS+1];
        int visited=0;
        for(int id:d.nearby(a,limit)) {
            if((visited++&63)==0&&cancelled(req))return empty(req);
            String word=d.words[id];
            if(word.equals(s))continue;
            int freq=d.scores[id]&255;
            if(!broken&&freq<80)continue;
            float cost=typo.distance(a,d.letters[id],limit,scratch);
            if(cost>limit)continue;
            if(!broken&&cost==0)continue;
            double score=.83-cost*.23+freq/255.0*.16;
            if(!broken&&score<(s.length()>=4?.65:.70))continue;
            ranker.add(word,score,cost==0?KoreanCorrectionContract.Source.DICTIONARY:KoreanCorrectionContract.Source.TYPO);
        }
        for(String w:ls.scores.keySet()) {
            if(cancelled(req))return empty(req);
            if(!KoreanTypoModel.korean(w)||KoreanTypoModel.broken(w))continue;
            float cost=typo.distance(a,KoreanTypoModel.letters(w),limit,scratch);
            if(cost<=limit)ranker.add(w,.79-cost*.23,KoreanCorrectionContract.Source.LEARNED);
        }
        return finish(req,ranker);
    }
    private boolean cancelled(KoreanCorrectionContract.Request r) {
        return closed||Thread.currentThread().isInterrupted()||!r.input.token.isCurrent();
    }
    private static KoreanCorrectionContract.Result empty(KoreanCorrectionContract.Request r) {
        return KoreanCorrectionContract.NONE.suggest(r,NextLearningContract.Snapshot.EMPTY);
    }
    private KoreanCorrectionContract.Result finish(KoreanCorrectionContract.Request r,KoreanCandidateRanker ranker) {
        return cancelled(r)?empty(r):new KoreanCorrectionContract.Result(r,ranker.finish());
    }
    /** Latest-only queue. Completion runs on worker, M must recheck token/live editor on main. */
    synchronized long submit(KoreanCorrectionContract.Request request,NextLearningContract.Snapshot learning,
                             Completion completion) {
        return submit(request,learning,false,completion);
    }

    synchronized long submit(KoreanCorrectionContract.Request request,NextLearningContract.Snapshot learning,
                             boolean sentence,Completion completion) {
        if(closed)throw new IllegalStateException("closed");
        cancel();
        final long g=generation;
        pending=new FutureTask<>(()->{
            KoreanCorrectionContract.Result result;
            try {
                result=sentence?NextSentenceCorrection.suggest(this,request,learning)
                        :NextSentenceCorrection.word(this,request,learning);
            } catch(RuntimeException unavailable) {
                result=empty(request);
            }
            if(g==generation&&!cancelled(request))completion.complete(g,result);
            return null;
        });
        worker.execute(pending);
        return g;
    }
    /** M rechecks this after dispatching completion to the editor thread. */
    boolean isCurrent(long requestGeneration,KoreanCorrectionContract.Result result) {
        return requestGeneration==generation&&!closed&&result.request.input.token.isCurrent();
    }
    synchronized void cancel() {
        generation++;
        if(pending!=null){pending.cancel(true);worker.remove(pending);pending=null;}
    }
    @Override public synchronized void close() {
        closed=true;cancel();worker.shutdownNow();dictionary=null;known=null;context=null;
    }
}

package com.superl3.s3keyboard;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** Host JVM benchmark; no physical Android latency or RSS claim. */
public final class KoreanCorrectionBenchmarkTest {
    @Test public void report() throws Exception {
        List<String> fixtures=KoreanCorrectionEngineTest.fixtures();
        for(KoreanTypoModel model:new KoreanTypoModel[]{KoreanTypoModel.dingul(),KoreanTypoModel.qwerty()}) {
            Runtime rt=Runtime.getRuntime();System.gc();long before=rt.totalMemory()-rt.freeMemory();
            try(KoreanCorrectionEngine engine=KoreanCorrectionEngineTest.engine(model)) {
                long t=System.nanoTime();
                engine.suggest(KoreanCorrectionEngineTest.request(NextEditorSessionTest.normal(),"고ㅔㄴ찮아요"),NextLearningContract.Snapshot.EMPTY);
                double cold=(System.nanoTime()-t)/1e6;
                System.gc();long after=rt.totalMemory()-rt.freeMemory();
                int correct=0,any=0,errors=0,positive=0,negative=0;
                for(String line:fixtures) {
                    if(line.startsWith("#")||line.isEmpty())continue;
                    String[] f=line.split("\t");
                    KoreanCorrectionContract.Result r=engine.suggest(KoreanCorrectionEngineTest.request(NextEditorSessionTest.normal(),f[1]),NextLearningContract.Snapshot.EMPTY);
                    String top=r.candidates.isEmpty()?"":r.candidates.get(0).replacement;
                    if(f[0].equals("preserve")){negative++;if(!top.isEmpty())errors++;}
                    else {positive++;if(top.equals(f[2]))correct++;if(r.candidates.stream().anyMatch(c->c.replacement.equals(f[2])))any++;}
                    System.out.println("FIXTURE "+f[0]+" "+f[1]+" -> "+top+" target="+f[2]);
                }
                double[] times=new double[200];String[] inputs={"고ㅔㄴ찮아요","안너ㅜㅇ하세요","엊ㅅ이","됬다","재밋네요","안녕하새요","쿠버네티스","괜찮아요"};
                for(int i=0;i<times.length;i++) {
                    long start=System.nanoTime();
                    engine.suggest(KoreanCorrectionEngineTest.request(NextEditorSessionTest.normal(),inputs[i%inputs.length]),NextLearningContract.Snapshot.EMPTY);
                    times[i]=(System.nanoTime()-start)/1e6;
                }
                Arrays.sort(times);
                System.out.printf(java.util.Locale.ROOT,"A_BENCH cold_ms=%.3f warm_p50=%.3f p95=%.3f p99=%.3f heap_delta_bytes=%d top1=%d/%d top8=%d/%d preserve_errors=%d/%d%n",
                        cold,times[99],times[189],times[197],after-before,correct,positive,any,positive,errors,negative);
            }
        }
    }
}

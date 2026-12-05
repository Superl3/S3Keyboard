package com.superl3.s3keyboard;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.superl3.s3keyboard.NextPanelSession.Command.*;

public class NextEditCommandExecutorTest {
    private static NextEditCommandExecutor.Window window(String text, int start, int end) {
        return NextEditCommandExecutor.Window.of(text, 0, start, end, true, true);
    }
    private static NextEditorSession session(int type, int flags, boolean remote) {
        return new NextEditorSession(NextEditorSession.Policy.from(EditorInputPolicy.DEFAULT, type, flags, remote, true));
    }
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;

    @Test public void emptyAndSelectionCollapse() {
        assertArrayEquals(new int[]{0,0}, NextEditCommandExecutor.move(window("",0,0), MOVE_LEFT));
        assertArrayEquals(new int[]{0,0}, NextEditCommandExecutor.move(window("",0,0), MOVE_RIGHT));
        assertArrayEquals(new int[]{1,1}, NextEditCommandExecutor.move(window("abcd",3,1), MOVE_LEFT));
        assertArrayEquals(new int[]{3,3}, NextEditCommandExecutor.move(window("abcd",1,3), MOVE_RIGHT));
    }
    @Test public void complexClustersMoveAndSelectAtomically() {
        String[] clusters = {"👩🏽‍💻","👨‍👩‍👧‍👦","🇰🇷","❤️","👍🏿","1️⃣","e\u0301","한","\r\n"};
        for (String cluster : clusters) {
            String text = "a" + cluster + "z";
            int end = 1 + cluster.length();
            assertArrayEquals(cluster, new int[]{end,end}, NextEditCommandExecutor.move(window(text,1,1), MOVE_RIGHT));
            assertArrayEquals(cluster, new int[]{1,1}, NextEditCommandExecutor.move(window(text,end,end), MOVE_LEFT));
            assertArrayEquals(cluster, new int[]{1,end}, NextEditCommandExecutor.move(window(text,1,1), SELECT_RIGHT));
            assertArrayEquals(cluster, new int[]{1,1}, NextEditCommandExecutor.move(window(text,1,end), SELECT_LEFT));
            if (cluster.length() > 1) assertNull(NextEditCommandExecutor.move(window(text,2,2), MOVE_LEFT));
        }
    }
    @Test public void wordsLinesAndAbsoluteOffsets() {
        String text = "alpha beta\r\n한글 문장";
        assertArrayEquals(new int[]{6,6}, NextEditCommandExecutor.move(window(text,10,10), WORD_LEFT));
        assertArrayEquals(new int[]{10,10}, NextEditCommandExecutor.move(window(text,6,6), WORD_RIGHT));
        assertArrayEquals(new int[]{12,12}, NextEditCommandExecutor.move(window(text,14,14), LINE_START));
        assertArrayEquals(new int[]{text.length(),text.length()}, NextEditCommandExecutor.move(window(text,14,14), LINE_END));
        NextEditCommandExecutor.Window shifted = NextEditCommandExecutor.Window.of("abc def",100,3,3,false,false);
        assertArrayEquals(new int[]{102,102}, NextEditCommandExecutor.move(shifted, MOVE_LEFT));
        assertNull(NextEditCommandExecutor.move(shifted, LINE_START));
    }
    @Test public void invalidOrTruncatedBoundaryFailsClosed() {
        assertNull(NextEditCommandExecutor.Window.of("\ud83d",0,0,0,true,true));
        assertNull(NextEditCommandExecutor.Window.of("x",Integer.MAX_VALUE,0,0,false,false));
        assertNull(NextEditCommandExecutor.move(NextEditCommandExecutor.Window.of("abc",8,1,1,false,false), MOVE_LEFT));
        assertNull(NextEditCommandExecutor.move(NextEditCommandExecutor.Window.of("abc",0,2,2,true,false), MOVE_RIGHT));
        assertNull(NextEditCommandExecutor.move(NextEditCommandExecutor.Window.of("🇰🇷🇺🇸a",8,4,4,false,true), MOVE_RIGHT));
    }

    private static class Fixture implements NextEditCommandExecutor.Authority {
        final NextPanelSession panels = new NextPanelSession();
        NextEditorSession session = NextEditCommandExecutorTest.session(TEXT, 0, false);
        NextPanelSession.Ticket ticket = panels.open(NextPanelSession.Panel.EDIT, session);
        final List<String> calls = new ArrayList<>();
        boolean accepted = true, swapDuringPrepare = false, prepared = true;
        int prepares, connections;
        InputConnection connection = newConnection();
        InputConnection newConnection() {
            return (InputConnection) Proxy.newProxyInstance(InputConnection.class.getClassLoader(),
                    new Class<?>[]{InputConnection.class}, (proxy, method, args) -> {
                calls.add(method.getName() + ":" + (args == null ? "" : args[0]));
                if (method.getReturnType() == boolean.class) return accepted;
                if (method.getReturnType() == int.class) return 0;
                return null;
            });
        }
        public NextEditorSession session() { return session; }
        public InputConnection connection() { connections++; return connection; }
        public boolean prepare(InputConnection expected) {
            prepares++;
            if (swapDuringPrepare) connection = newConnection();
            return prepared;
        }
        public boolean contextMenu(InputConnection expected, int actionId) {
            return expected == connection && expected.performContextMenuAction(actionId);
        }
        boolean run(NextPanelSession.Command command) {
            return NextEditCommandExecutor.dispatch(panels,ticket,this,command,null,null);
        }
    }

    @Test public void actualInputConnectionContextActionsNoFallback() {
        Fixture f = new Fixture();
        assertTrue(f.run(COPY)); assertTrue(f.run(CUT)); assertTrue(f.run(PASTE));
        assertTrue(f.run(SELECT_ALL)); assertTrue(f.run(UNDO)); assertTrue(f.run(REDO));
        assertEquals(List.of("performContextMenuAction:"+android.R.id.copy,
                "performContextMenuAction:"+android.R.id.cut,
                "performContextMenuAction:"+android.R.id.paste,
                "performContextMenuAction:"+android.R.id.selectAll,
                "performContextMenuAction:"+android.R.id.undo,
                "performContextMenuAction:"+android.R.id.redo), f.calls);
        f.accepted=false;
        assertFalse(f.run(PASTE));
        assertEquals(7,f.calls.size());
    }
    @Test public void connectionReplacementDuringPrepareCannotDispatch() {
        Fixture f=new Fixture(); f.swapDuringPrepare=true;
        assertFalse(f.run(COPY)); assertEquals(1,f.prepares); assertTrue(f.calls.isEmpty());
    }
    @Test public void closedReplacedAndCompetingTicketNeverReadEditor() {
        Fixture f=new Fixture();
        f.session.close(); assertFalse(f.run(COPY)); assertEquals(0,f.connections);
        f.session=session(TEXT,0,false); assertFalse(f.run(PASTE)); assertEquals(0,f.connections);
        f.ticket=f.panels.open(NextPanelSession.Panel.EDIT,f.session);
        f.panels.open(NextPanelSession.Panel.EMOJI,f.session);
        assertFalse(f.run(CUT)); assertEquals(0,f.connections);
    }
    @Test public void restrictedFieldsNeverObtainConnection() {
        for (int type : new int[]{InputType.TYPE_NULL,InputType.TYPE_CLASS_NUMBER,
                TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                TEXT|InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,TEXT|InputType.TYPE_TEXT_VARIATION_URI,
                TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,TEXT|InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT}) {
            Fixture f=new Fixture(); f.session=session(type,0,false);
            f.ticket=f.panels.open(NextPanelSession.Panel.EDIT,f.session);
            assertNull(f.ticket); assertFalse(f.run(COPY)); assertEquals(0,f.connections);
        }
        Fixture f=new Fixture(); f.session=session(TEXT,0,true);
        assertNull(f.panels.open(NextPanelSession.Panel.EDIT,f.session)); assertFalse(f.run(PASTE));
        assertEquals(0,f.connections);
    }
    @Test public void explicitEmojiAllowlistAndAcceptedCommitOnly() throws IOException {
        NextEmojiCatalog catalog=NextEmojiCatalogTest.catalog();
        Fixture f=new Fixture();
        f.ticket=f.panels.open(NextPanelSession.Panel.EMOJI,f.session);
        assertFalse(NextEditCommandExecutor.dispatch(f.panels,f.ticket,f,INSERT_EMOJI,"arbitrary text",catalog));
        assertEquals(0,f.connections);
        String glyph="👩🏽‍💻";
        assertTrue(NextEditCommandExecutor.dispatch(f.panels,f.ticket,f,INSERT_EMOJI,glyph,catalog));
        assertEquals(List.of("commitText:"+glyph),f.calls);
        f.accepted=false;
        assertFalse(NextEditCommandExecutor.dispatch(f.panels,f.ticket,f,INSERT_EMOJI,glyph,catalog));
        assertEquals(2,f.calls.size());
        assertFalse(NextEditCommandExecutor.dispatchClipboardText(f.panels,f.ticket,f,"clipboard"));
    }
    @Test public void storedClipboardOnlyThroughActiveEditTicket() {
        Fixture f=new Fixture();
        assertTrue(NextEditCommandExecutor.dispatchClipboardText(f.panels,f.ticket,f,"한글 clipboard"));
        assertEquals(List.of("commitText:한글 clipboard"),f.calls);
        f.panels.close();
        assertFalse(NextEditCommandExecutor.dispatchClipboardText(f.panels,f.ticket,f,"stale"));
        assertEquals(1,f.calls.size());
    }
    @Test public void noSuggestionsAndNoLearningAreRespected() {
        NextEditorSession no = session(TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,0,false);
        assertTrue(no.policy.panels); assertFalse(no.policy.correction); assertFalse(no.policy.learning);
        NextEditorSession noLearning=session(TEXT,EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING,false);
        assertTrue(noLearning.policy.panels); assertFalse(noLearning.policy.learning);
    }
}

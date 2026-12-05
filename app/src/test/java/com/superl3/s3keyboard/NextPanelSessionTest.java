package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public final class NextPanelSessionTest {
    @Test public void panelTicketsAreExclusiveAndBoundToEditorSession() {
        NextPanelSession panels = new NextPanelSession();
        NextEditorSession session = NextEditorSessionTest.normal();
        int[] calls = {0};
        NextPanelSession.Target target = (command, emoji) -> { calls[0]++; return true; };
        NextPanelSession.Ticket edit = panels.open(NextPanelSession.Panel.EDIT, session);
        assertTrue(panels.execute(edit, session, NextPanelSession.Command.COPY, null, target));
        session.invalidate(); // Editing selection updates do not close the same panel.
        assertTrue(panels.execute(edit, session, NextPanelSession.Command.SELECT_RIGHT, null, target));
        NextPanelSession.Ticket emoji = panels.open(NextPanelSession.Panel.EMOJI, session);
        assertFalse(panels.execute(edit, session, NextPanelSession.Command.COPY, null, target));
        assertFalse(panels.execute(emoji, session, NextPanelSession.Command.COPY, null, target));
        assertTrue(panels.execute(emoji, session, NextPanelSession.Command.INSERT_EMOJI, "\uD83D\uDE00", target));
        assertFalse(panels.execute(emoji, NextEditorSessionTest.normal(), NextPanelSession.Command.INSERT_EMOJI, "x", target));
        session.close();
        assertFalse(panels.execute(emoji, session, NextPanelSession.Command.INSERT_EMOJI, "x", target));
        assertEquals(3, calls[0]);
    }

    @Test public void wireIdsRoundTripAndRestrictedFieldCannotOpenPanel() {
        for (NextPanelSession.Command command : NextPanelSession.Command.values())
            assertSame(command, NextPanelSession.Command.fromWireId(command.wireId()));
        assertNull(new NextPanelSession().open(NextPanelSession.Panel.EDIT,
                NextEditorSessionTest.session(android.text.InputType.TYPE_NULL, 0, false, true)));
    }
}

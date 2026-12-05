package com.superl3.s3keyboard;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Owns enhanced Text Tools UI/launch integration, not the live InputConnection. */
final class NextClipboardRuntime {
    private NextClipboardRuntime() {}

    static View create(Context context, NextPanelSession panels, NextPanelSession.Ticket ticket,
                       Supplier<NextEditorSession> session, NextEditCommandExecutor.Authority authority,
                       BooleanSupplier allowed, Supplier<android.view.inputmethod.EditorInfo> editorInfo,
                       Runnable back, Runnable dismiss) {
        BooleanSupplier active = () -> allowed.getAsBoolean() && panels.isActive(ticket, session.get());
        NextClipboardPanelController controller = new NextClipboardPanelController(panels, ticket, session,
                new NextClipboardPanelController.Host() {
                    public boolean insert(String text) {
                        return active.getAsBoolean()
                                && NextEditCommandExecutor.dispatchClipboardText(panels, ticket, authority, text);
                    }
                    public boolean imageAvailable() { return active.getAsBoolean() && NextImageClipboard.available(editorInfo.get()); }
                    public boolean insertImage() {
                        return active.getAsBoolean() && NextEditCommandExecutor.dispatchClipboardImage(
                                panels, ticket, authority, context, editorInfo);
                    }
                    public void editSaved(String id) {
                        if (!active.getAsBoolean()) return;
                        for (TextToolsStore.Item item : new TextToolsStore(context).getItems()) {
                            if (item.id.equals(id)) {
                                launch(context, dismiss, TextToolsEditActivity.MODE_SAVED_ITEM,
                                        TextToolsEditActivity.EXTRA_ITEM_ID, id);
                                return;
                            }
                        }
                    }
                    public void editReserved(GestureAction action) {
                        if (!active.getAsBoolean() || action == null) return;
                        if (action == GestureAction.TAP || action == GestureAction.LEFT
                                || action == GestureAction.RIGHT || action == GestureAction.UP)
                            launch(context, dismiss, TextToolsEditActivity.MODE_RESERVED_PHRASE,
                                    TextToolsEditActivity.EXTRA_GESTURE_ACTION, action.name());
                    }
                    public void back() { if (active.getAsBoolean()) back.run(); }
                    public void dismiss() { if (active.getAsBoolean()) dismiss.run(); }
                });
        return controller.create(context);
    }

    private static void launch(Context context, Runnable dismiss, String mode, String extra, String value) {
        dismiss.run();
        Intent intent = new Intent(context, TextToolsEditActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(TextToolsEditActivity.EXTRA_MODE, mode);
        intent.putExtra(extra, value);
        context.startActivity(intent);
    }
}

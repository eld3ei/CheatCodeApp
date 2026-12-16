package org.eld3ei.util;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import org.eld3ei.config.CheatRule;
import org.eld3ei.core.CheatEngine;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SyntheticKeysTest {

    @Test
    void mailStillMatchesDuringActivationBackspaceSuppression() throws Exception {
        try {
            SyntheticKeys.suppress(10_000);
            CheatEngine engine = new CheatEngine();
            engine.setRules(List.of(CheatRule.parse("mail", "eld3ei@gmail.com")));
            engine.activate();
            CheatEngine.Match match = null;
            for (int code : new int[]{NativeKeyEvent.VC_M, NativeKeyEvent.VC_A,
                    NativeKeyEvent.VC_I, NativeKeyEvent.VC_L}) {
                NativeKeyEvent event = event(code, 0);
                assertFalse(SyntheticKeys.isSuppressed(event), "Real letter input must not be discarded");
                match = engine.feed(KeyEventConverter.toChar(event));
            }
            assertNotNull(match);
            assertEquals("mail", match.rule().code());
        } finally {
            resetSuppression();
        }
    }

    @Test
    void suppressesSimulatedKeysButPreservesLettersAndExitKeys() throws Exception {
        try {
            SyntheticKeys.suppress(10_000);
            assertTrue(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_BACKSPACE, 0)));
            assertTrue(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_LEFT, 0)));
            assertTrue(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_CONTROL, 0)));
            assertTrue(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_V, NativeKeyEvent.CTRL_MASK)));
            assertFalse(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_V, 0)));
            assertFalse(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_ESCAPE, 0)));
            assertFalse(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_BACKQUOTE, 0)));
            resetSuppression();
            assertFalse(SyntheticKeys.isSuppressed(event(NativeKeyEvent.VC_BACKSPACE, 0)));
        } finally {
            resetSuppression();
        }
    }

    private static NativeKeyEvent event(int code, int modifiers) {
        return new NativeKeyEvent(NativeKeyEvent.NATIVE_KEY_PRESSED,
                modifiers, 0, code, NativeKeyEvent.CHAR_UNDEFINED);
    }

    private static void resetSuppression() throws Exception {
        Field ignoreUntil = SyntheticKeys.class.getDeclaredField("ignoreUntil");
        ignoreUntil.setAccessible(true);
        ignoreUntil.setLong(null, 0);
    }
}

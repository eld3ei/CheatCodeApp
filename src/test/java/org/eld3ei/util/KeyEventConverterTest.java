package org.eld3ei.util;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import org.eld3ei.config.CheatRule;
import org.eld3ei.core.CheatEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeyEventConverterTest {

    @ParameterizedTest
    @CsvSource({
            "VC_A,a", "VC_B,b", "VC_C,c", "VC_D,d", "VC_E,e", "VC_F,f",
            "VC_G,g", "VC_H,h", "VC_I,i", "VC_J,j", "VC_K,k", "VC_L,l",
            "VC_M,m", "VC_N,n", "VC_O,o", "VC_P,p", "VC_Q,q", "VC_R,r",
            "VC_S,s", "VC_T,t", "VC_U,u", "VC_V,v", "VC_W,w", "VC_X,x",
            "VC_Y,y", "VC_Z,z", "VC_0,0", "VC_1,1", "VC_2,2", "VC_3,3",
            "VC_4,4", "VC_5,5", "VC_6,6", "VC_7,7", "VC_8,8", "VC_9,9"
    })
    void convertsNativeKeys(String constant, char expected) throws Exception {
        int code = NativeKeyEvent.class.getField(constant).getInt(null);
        assertEquals(expected, KeyEventConverter.toChar(event(code, 0)));
    }

    @ParameterizedTest
    @CsvSource({
            "VC_0,')'", "VC_1,!", "VC_2,@", "VC_3,#", "VC_4,$",
            "VC_5,%", "VC_6,^", "VC_7,&", "VC_8,*", "VC_9,("
    })
    void convertsShiftedDigits(String constant, char expected) throws Exception {
        int code = NativeKeyEvent.class.getField(constant).getInt(null);
        assertEquals(expected, KeyEventConverter.toChar(event(code, NativeKeyEvent.SHIFT_MASK)));
    }

    @Test
    void mailKeyPressesMatchConfiguredAction() {
        CheatEngine engine = new CheatEngine();
        CheatRule rule = CheatRule.parse("mail", "eld3ei@gmail.com");
        engine.setRules(List.of(rule));
        engine.activate();
        int[] codes = {NativeKeyEvent.VC_M, NativeKeyEvent.VC_A,
                NativeKeyEvent.VC_I, NativeKeyEvent.VC_L};
        CheatEngine.Match match = null;
        for (int index = 0; index < codes.length; index++) {
            char typed = KeyEventConverter.toChar(event(codes[index], 0));
            assertNotEquals(0, typed, "A letter key must reach the matcher");
            match = engine.feed(typed);
            if (index < codes.length - 1) {
                assertNull(match);
            }
        }
        assertNotNull(match);
        assertEquals(rule, match.rule());
        assertEquals(4, match.typedLength());
    }

    @Test
    void ignoresShortcutsAndFunctionKeysButNormalizesShiftedLetters() {
        assertEquals(0, KeyEventConverter.toChar(event(NativeKeyEvent.VC_A, NativeKeyEvent.CTRL_MASK)));
        assertEquals(0, KeyEventConverter.toChar(event(NativeKeyEvent.VC_A, NativeKeyEvent.ALT_MASK)));
        assertEquals(0, KeyEventConverter.toChar(event(NativeKeyEvent.VC_A, NativeKeyEvent.META_MASK)));
        assertEquals(0, KeyEventConverter.toChar(event(NativeKeyEvent.VC_F1, 0)));
        assertEquals('m', KeyEventConverter.toChar(event(NativeKeyEvent.VC_M, NativeKeyEvent.SHIFT_MASK)));
        assertEquals(';', KeyEventConverter.toChar(event(NativeKeyEvent.VC_SEMICOLON, 0)));
        assertEquals(':', KeyEventConverter.toChar(event(NativeKeyEvent.VC_SEMICOLON, NativeKeyEvent.SHIFT_MASK)));
    }

    private static NativeKeyEvent event(int code, int modifiers) {
        return new NativeKeyEvent(NativeKeyEvent.NATIVE_KEY_PRESSED,
                modifiers, 0, code, NativeKeyEvent.CHAR_UNDEFINED);
    }
}

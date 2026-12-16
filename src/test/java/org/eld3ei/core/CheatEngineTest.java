package org.eld3ei.core;

import org.eld3ei.config.CheatRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CheatEngineTest {

    @Test
    void canExecuteSameRuleRepeatedlyWithoutReactivation() {
        CheatEngine engine = engine("mail");
        engine.activate();
        for (int attempt = 0; attempt < 3; attempt++) {
            CheatEngine.Match match = type(engine, "mail");
            assertNotNull(match);
            assertEquals("mail", match.rule().code());
            assertEquals(4, match.typedLength());
            assertTrue(engine.isActive());
        }
    }

    @Test
    void completedCodeCannotBeReusedAsPrefixForNextMatch() {
        CheatEngine engine = new CheatEngine();
        engine.setRules(List.of(CheatRule.parse("ab", "first"), CheatRule.parse("bc", "second")));
        engine.activate();
        assertNotNull(type(engine, "ab"));
        assertNull(engine.feed('c'), "The previous match's b must not match bc again");
        assertNotNull(type(engine, "bc"));
        assertTrue(engine.isActive());
    }

    @Test
    void onlyExplicitDeactivationStopsMatchingAndReactivationClearsPartialCode() {
        CheatEngine engine = engine("mail");
        engine.activate();
        assertNull(type(engine, "ma"));
        engine.deactivate();
        assertFalse(engine.isActive());
        assertNull(type(engine, "mail"));
        engine.activate();
        assertNull(type(engine, "il"));
        assertNotNull(type(engine, "mail"));
        assertTrue(engine.isActive());
    }

    private static CheatEngine engine(String code) {
        CheatEngine engine = new CheatEngine();
        engine.setRules(List.of(CheatRule.parse(code, "text")));
        return engine;
    }

    private static CheatEngine.Match type(CheatEngine engine, String text) {
        CheatEngine.Match match = null;
        for (char character : text.toCharArray()) {
            match = engine.feed(character);
        }
        return match;
    }
}

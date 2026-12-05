package xanthian.dimensional_traders.config;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class TradeCsvTest {
    @Test void supportsStockAndLegacyDefaults() throws Exception {
        var errors = new ArrayList<String>();
        var rows = TradeCsv.parse(new StringReader("input,amount,output,amount,xp,stock\nminecraft:emerald,1,minecraft:stone,16,2,5\nminecraft:emerald,1,minecraft:stone,16,,\n"), errors::add);
        assertEquals(2, rows.get(0).xpOrDefault(1));
        assertEquals(5, rows.get(0).stockOrDefault(8));
        assertEquals(1, rows.get(1).xpOrDefault(1));
        assertEquals(8, rows.get(1).stockOrDefault(8));
        var legacy = TradeCsv.parse(new StringReader("input,amount,output,amount,xp\nminecraft:emerald,1,minecraft:stone,16,3\n"), errors::add);
        assertEquals(8, legacy.getFirst().stockOrDefault(8));
        assertTrue(errors.isEmpty());
    }
    @Test void rejectsInvalidStock() throws Exception {
        var errors = new ArrayList<String>();
        assertThrows(IOException.class, () -> TradeCsv.parse(new StringReader("input,amount,output,amount,xp,stock\nminecraft:emerald,1,minecraft:stone,16,1,0\nminecraft:emerald,1,minecraft:stone,16,1,-1\nminecraft:emerald,1,minecraft:stone,16,1,1025\nminecraft:emerald,1,minecraft:stone,16,1,1.5\nminecraft:emerald,1,minecraft:stone,16,1,1024\n"), errors::add));
        assertEquals(4, errors.size());
    }
    @Test void supportsExplicitBlankAndZeroVillagerXp() throws Exception {
        var errors = new ArrayList<String>();
        var rows = TradeCsv.parse(new StringReader("# help\ninput,amount,output,amount,xp\nminecraft:emerald,1,minecraft:stone,16,7\nminecraft:emerald,1,minecraft:stone,16,\nminecraft:emerald,1,minecraft:stone,16,0\n"), errors::add);
        assertEquals(7, rows.get(0).xpOrDefault(2));
        assertEquals(2, rows.get(1).xpOrDefault(2));
        assertEquals(0, rows.get(2).xpOrDefault(2));
        assertTrue(errors.isEmpty());
    }
    @Test void rejectsWholeFileIfAnyXpIsInvalid() {
        var errors = new ArrayList<String>();
        assertThrows(IOException.class, () -> TradeCsv.parse(new StringReader("input,amount,output,amount,xp\nminecraft:emerald,1,minecraft:stone,16,-1\nminecraft:emerald,1,minecraft:stone,16,251\nminecraft:emerald,1,minecraft:stone,16,no\nminecraft:emerald,1,minecraft:stone,16,1.5\nminecraft:emerald,1,minecraft:stone,16,250\n"), errors::add));
        assertEquals(4, errors.size());
    }
    @Test void readsBomCommentsAndWhitespace() throws Exception {
        var errors = new ArrayList<String>();
        var rows = TradeCsv.parse(new StringReader("\uFEFF# comment\ninput,amount,output,amount\n minecraft:emerald , 2 , example:gem , 4\n"), errors::add);
        assertEquals(new TradeCsv.Row("minecraft:emerald", 2, "example:gem", 4), rows.getFirst());
        assertEquals(3, rows.getFirst().xpOrDefault(3));
        assertTrue(errors.isEmpty());
    }
    @Test void rejectsWholeFileAndReportsInvalidLineNumbers() {
        var errors = new ArrayList<String>();
        assertThrows(IOException.class, () -> TradeCsv.parse(new StringReader("input,amount,output,amount\nminecraft:emerald,0,minecraft:stone,1\nminecraft:emerald,1,minecraft:stone,16\nbad,1,minecraft:stone,1\nminecraft:stone,no,minecraft:emerald,1\na,b,c\n"), errors::add));
        assertEquals(4, errors.size());
        assertTrue(errors.getFirst().startsWith("line 2:"));
    }
    @Test void requiresHeaderAndAllowsAnEmptyPool() throws Exception {
        assertThrows(IOException.class, () -> TradeCsv.parse(new StringReader("minecraft:stone,1,minecraft:emerald,1"), fail -> {}));
        assertThrows(IOException.class, () -> TradeCsv.parse(new StringReader("# only comments"), fail -> {}));
        assertTrue(TradeCsv.parse(new StringReader("input,amount,output,amount\n"), fail -> {}).isEmpty());
    }
}

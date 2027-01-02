package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NationKeyTest {
    @Test
    void theFourKeepTheirBytesAndTheirNames() {
        NationKey[] keys = {NationKey.NONE, NationKey.CANDELIS, NationKey.ORDVARG, NationKey.TIDEMARE, NationKey.SWAIN};
        String[] names = {"", "candelis", "ordvarg", "tidemare", "swain"};
        for (int id = 0; id < keys.length; id++) {
            assertEquals(names[id], keys[id].key());
            assertEquals(id, keys[id].id().id());
            assertEquals(keys[id], NationKey.fromId(id));
            assertEquals(keys[id], NationKey.parse(names[id]));
            assertEquals(keys[id], NationKey.of(NationId.fromId(id)));
            assertEquals(id != 0, keys[id].isBuiltIn());
        }
    }

    @Test
    void formerNamesAreReadAndNeverWritten() {
        assertEquals(NationKey.TIDEMARE, NationKey.parse("tidemar"));
        assertEquals(NationKey.SWAIN, NationKey.parse("swayn"));
        assertEquals("tidemare", NationKey.parse("flickermark:tidemar").toString());
        assertEquals("swain", NationKey.parse(" Swayn ").toString());
        assertEquals(NationId.TIDEMARE, NationKey.parse("tidemar").id());
    }

    @Test
    void aNationFromSomewhereElseIsKept() {
        NationKey hollow = NationKey.parse("hollowroot");
        assertEquals("hollowroot", hollow.key());
        assertFalse(hollow.isNone());
        assertFalse(hollow.isBuiltIn());
        assertSame(NationId.NONE, hollow.id());
        assertNotEquals(NationKey.NONE, hollow);
        assertEquals(hollow, NationKey.parse(hollow.toString()));
        NationKey theirs = NationKey.parse("other_pack:realms/candelis");
        assertEquals("other_pack:realms/candelis", theirs.key());
        assertFalse(theirs.isBuiltIn(), "a nation of another pack is not ours because of its name");
        assertEquals(theirs, NationKey.parse(theirs.key()));
    }

    @Test
    void ourOwnPrefixMakesNoDifference() {
        assertEquals(NationKey.CANDELIS, NationKey.parse("flickermark:candelis"));
        assertEquals(NationKey.ORDVARG, NationKey.parse("fluctlight:ordvarg"));
    }

    @Test
    void whatIsNoNameIsNobody() {
        for (String s : new String[]{null, "", "  ", "two words", ":", "a:", ":b", "a:b:c", "a/b", "名", "x".repeat(NationKey.LONGEST + 1)}) {
            assertTrue(NationKey.parse(s).isNone(), "read a nation in " + s);
        }
        assertThrows(IllegalArgumentException.class, () -> new NationKey("Not A Name"));
    }
}

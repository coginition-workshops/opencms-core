
package org.opencms.lock;

import junit.framework.TestCase;

public class TestCmsLockType extends TestCase {

    public void testValueOfExclusive() {

        assertEquals(CmsLockType.EXCLUSIVE, CmsLockType.valueOf(4));
    }

    public void testValueOfInherited() {

        assertEquals(CmsLockType.INHERITED, CmsLockType.valueOf(3));
    }

    public void testValueOfSharedExclusive() {

        assertEquals(CmsLockType.SHARED_EXCLUSIVE, CmsLockType.valueOf(2));
    }

    public void testValueOfSharedInherited() {

        assertEquals(CmsLockType.SHARED_INHERITED, CmsLockType.valueOf(1));
    }

    public void testValueOfTemporary() {

        assertEquals(CmsLockType.TEMPORARY, CmsLockType.valueOf(6));
    }

    public void testValueOfPublish() {

        assertEquals(CmsLockType.PUBLISH, CmsLockType.valueOf(7));
    }

    public void testValueOfUnlocked() {

        assertEquals(CmsLockType.UNLOCKED, CmsLockType.valueOf(0));
    }

    public void testValueOfDefault() {

        assertEquals(CmsLockType.UNLOCKED, CmsLockType.valueOf(999));
    }

    public void testValueOfNegative() {

        assertEquals(CmsLockType.UNLOCKED, CmsLockType.valueOf(-1));
    }

    public void testIsExclusive() {

        assertTrue(CmsLockType.EXCLUSIVE.isExclusive());
        assertTrue(CmsLockType.TEMPORARY.isExclusive());
        assertTrue(CmsLockType.SHALLOW.isExclusive());
        assertFalse(CmsLockType.INHERITED.isExclusive());
        assertFalse(CmsLockType.SHARED_EXCLUSIVE.isExclusive());
        assertFalse(CmsLockType.UNLOCKED.isExclusive());
        assertFalse(CmsLockType.PUBLISH.isExclusive());
    }

    public void testIsDirectlyInherited() {

        assertTrue(CmsLockType.INHERITED.isDirectlyInherited());
        assertFalse(CmsLockType.SHARED_INHERITED.isDirectlyInherited());
        assertFalse(CmsLockType.EXCLUSIVE.isDirectlyInherited());
        assertFalse(CmsLockType.UNLOCKED.isDirectlyInherited());
    }

    public void testIsInherited() {

        assertTrue(CmsLockType.INHERITED.isInherited());
        assertTrue(CmsLockType.SHARED_INHERITED.isInherited());
        assertFalse(CmsLockType.EXCLUSIVE.isInherited());
        assertFalse(CmsLockType.TEMPORARY.isInherited());
        assertFalse(CmsLockType.UNLOCKED.isInherited());
    }

    public void testIsPersistent() {

        assertTrue(CmsLockType.EXCLUSIVE.isPersistent());
        assertTrue(CmsLockType.PUBLISH.isPersistent());
        assertFalse(CmsLockType.TEMPORARY.isPersistent());
        assertFalse(CmsLockType.INHERITED.isPersistent());
        assertFalse(CmsLockType.UNLOCKED.isPersistent());
        assertFalse(CmsLockType.SHALLOW.isPersistent());
    }

    public void testIsPublish() {

        assertTrue(CmsLockType.PUBLISH.isPublish());
        assertFalse(CmsLockType.EXCLUSIVE.isPublish());
        assertFalse(CmsLockType.UNLOCKED.isPublish());
    }

    public void testIsShallow() {

        assertTrue(CmsLockType.SHALLOW.isShallow());
        assertFalse(CmsLockType.EXCLUSIVE.isShallow());
        assertFalse(CmsLockType.TEMPORARY.isShallow());
        assertFalse(CmsLockType.UNLOCKED.isShallow());
    }

    public void testIsShared() {

        assertTrue(CmsLockType.SHARED_EXCLUSIVE.isShared());
        assertTrue(CmsLockType.SHARED_INHERITED.isShared());
        assertFalse(CmsLockType.EXCLUSIVE.isShared());
        assertFalse(CmsLockType.INHERITED.isShared());
        assertFalse(CmsLockType.UNLOCKED.isShared());
    }

    public void testIsSharedExclusive() {

        assertTrue(CmsLockType.SHARED_EXCLUSIVE.isSharedExclusive());
        assertFalse(CmsLockType.SHARED_INHERITED.isSharedExclusive());
        assertFalse(CmsLockType.EXCLUSIVE.isSharedExclusive());
    }

    public void testIsSharedInherited() {

        assertTrue(CmsLockType.SHARED_INHERITED.isSharedInherited());
        assertFalse(CmsLockType.SHARED_EXCLUSIVE.isSharedInherited());
        assertFalse(CmsLockType.INHERITED.isSharedInherited());
    }

    public void testIsSystem() {

        assertTrue(CmsLockType.PUBLISH.isSystem());
        assertFalse(CmsLockType.EXCLUSIVE.isSystem());
        assertFalse(CmsLockType.TEMPORARY.isSystem());
        assertFalse(CmsLockType.UNLOCKED.isSystem());
    }

    public void testIsTemporary() {

        assertTrue(CmsLockType.TEMPORARY.isTemporary());
        assertTrue(CmsLockType.SHALLOW.isTemporary());
        assertFalse(CmsLockType.EXCLUSIVE.isTemporary());
        assertFalse(CmsLockType.INHERITED.isTemporary());
        assertFalse(CmsLockType.UNLOCKED.isTemporary());
    }

    public void testIsUnlocked() {

        assertTrue(CmsLockType.UNLOCKED.isUnlocked());
        assertFalse(CmsLockType.EXCLUSIVE.isUnlocked());
        assertFalse(CmsLockType.TEMPORARY.isUnlocked());
        assertFalse(CmsLockType.PUBLISH.isUnlocked());
    }

    public void testToStringExclusive() {

        assertEquals("exclusive", CmsLockType.EXCLUSIVE.toString());
    }

    public void testToStringTemporary() {

        assertEquals("temporary exclusive", CmsLockType.TEMPORARY.toString());
    }

    public void testToStringInherited() {

        assertEquals("inherited", CmsLockType.INHERITED.toString());
    }

    public void testToStringSharedExclusive() {

        assertEquals("shared exclusive", CmsLockType.SHARED_EXCLUSIVE.toString());
    }

    public void testToStringSharedInherited() {

        assertEquals("shared inherited", CmsLockType.SHARED_INHERITED.toString());
    }

    public void testToStringPublish() {

        assertEquals("publish", CmsLockType.PUBLISH.toString());
    }

    public void testToStringUnlocked() {

        assertEquals("unlocked", CmsLockType.UNLOCKED.toString());
    }

    public void testToStringShallow() {

        assertEquals("shallow", CmsLockType.SHALLOW.toString());
    }

    public void testAllTypesAreDifferent() {

        CmsLockType[] types = {
            CmsLockType.EXCLUSIVE,
            CmsLockType.INHERITED,
            CmsLockType.SHARED_EXCLUSIVE,
            CmsLockType.SHARED_INHERITED,
            CmsLockType.TEMPORARY,
            CmsLockType.PUBLISH,
            CmsLockType.UNLOCKED,
            CmsLockType.SHALLOW};
        for (int i = 0; i < types.length; i++) {
            for (int j = i + 1; j < types.length; j++) {
                assertFalse(
                    types[i].toString() + " should not equal " + types[j].toString(),
                    types[i] == types[j]);
            }
        }
    }

    public void testExclusiveIsNotShared() {

        assertFalse(CmsLockType.EXCLUSIVE.isShared());
        assertFalse(CmsLockType.EXCLUSIVE.isSharedExclusive());
        assertFalse(CmsLockType.EXCLUSIVE.isSharedInherited());
    }

    public void testShallowProperties() {

        assertTrue(CmsLockType.SHALLOW.isShallow());
        assertTrue(CmsLockType.SHALLOW.isExclusive());
        assertTrue(CmsLockType.SHALLOW.isTemporary());
        assertFalse(CmsLockType.SHALLOW.isPersistent());
        assertFalse(CmsLockType.SHALLOW.isInherited());
        assertFalse(CmsLockType.SHALLOW.isShared());
        assertFalse(CmsLockType.SHALLOW.isUnlocked());
        assertFalse(CmsLockType.SHALLOW.isSystem());
    }

    public void testPublishProperties() {

        assertTrue(CmsLockType.PUBLISH.isPublish());
        assertTrue(CmsLockType.PUBLISH.isPersistent());
        assertTrue(CmsLockType.PUBLISH.isSystem());
        assertFalse(CmsLockType.PUBLISH.isExclusive());
        assertFalse(CmsLockType.PUBLISH.isInherited());
        assertFalse(CmsLockType.PUBLISH.isShared());
        assertFalse(CmsLockType.PUBLISH.isTemporary());
        assertFalse(CmsLockType.PUBLISH.isUnlocked());
    }
}

package org.opencms.json;

import org.opencms.test.OpenCmsTestProperties;

import junit.framework.Test;
import junit.framework.TestSuite;

public final class AllTests {

    private AllTests() {

    }

    public static Test suite() {

        TestSuite suite = new TestSuite("Tests for package " + AllTests.class.getPackage().getName());
        OpenCmsTestProperties.initialize(org.opencms.test.AllTests.TEST_PROPERTIES_PATH);
        suite.addTest(new TestSuite(TestJSONObject.class));
        suite.addTest(new TestSuite(TestJSONArray.class));
        suite.addTest(new TestSuite(TestJSONTokener.class));
        return suite;
    }
}

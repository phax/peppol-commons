/*
 * Copyright (C) 2015-2026 Philip Helger
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.peppolid.bdxr.smp2.doctype;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.helger.unittest.support.TestHelper;

/**
 * Test class for class {@link BDXR2DocumentTypeIdentifier}.
 *
 * @author Philip Helger
 */
public final class BDXR2DocumentTypeIdentifierTest
{
  @Test
  public void testBasicMethods ()
  {
    final BDXR2DocumentTypeIdentifier aID1 = new BDXR2DocumentTypeIdentifier ("scheme-test", "value");
    final BDXR2DocumentTypeIdentifier aID2 = new BDXR2DocumentTypeIdentifier ("scheme-test", "value");
    final BDXR2DocumentTypeIdentifier aID3 = new BDXR2DocumentTypeIdentifier ("scheme2-test", "value");
    final BDXR2DocumentTypeIdentifier aID4 = new BDXR2DocumentTypeIdentifier ("scheme-test", "value2");
    TestHelper.testDefaultImplementationWithEqualContentObject (aID1, aID2);
    TestHelper.testDefaultImplementationWithEqualContentObject (aID1, aID1.getClone ());
    TestHelper.testDefaultImplementationWithEqualContentObject (aID1, new BDXR2DocumentTypeIdentifier (aID1));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aID1, aID3);
    TestHelper.testDefaultImplementationWithDifferentContentObject (aID1, aID4);
    assertEquals ("scheme-test", aID1.getScheme ());
    assertEquals ("value", aID1.getValue ());
  }
}

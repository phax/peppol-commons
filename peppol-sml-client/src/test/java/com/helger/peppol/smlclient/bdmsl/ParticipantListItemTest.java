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
package com.helger.peppol.smlclient.bdmsl;

import org.junit.Test;

import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.factory.PeppolIdentifierFactory;
import com.helger.unittest.support.TestHelper;

/**
 * Test class for class {@link ParticipantListItem}.
 *
 * @author Philip Helger
 */
public final class ParticipantListItemTest
{
  @Test
  public void testBasicMethods ()
  {
    final IParticipantIdentifier aPI1 = PeppolIdentifierFactory.INSTANCE.createParticipantIdentifierWithDefaultScheme ("9915:test");
    final IParticipantIdentifier aPI2 = PeppolIdentifierFactory.INSTANCE.createParticipantIdentifierWithDefaultScheme ("9915:test2");
    final ParticipantListItem aItem = new ParticipantListItem ("SMP-1", aPI1);
    TestHelper.testDefaultImplementationWithEqualContentObject (aItem, new ParticipantListItem ("SMP-1", aPI1));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aItem, new ParticipantListItem ("SMP-2", aPI1));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aItem, new ParticipantListItem ("SMP-1", aPI2));
  }
}

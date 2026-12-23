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
package com.helger.smpclient.httpclient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.time.Duration;

import org.junit.Test;

/**
 * Test class for class {@link SMPHttpClientSettings}.
 *
 * @author Philip Helger
 */
public final class SMPHttpClientSettingsTest
{
  @Test
  public void testDefaults ()
  {
    final SMPHttpClientSettings aSettings = new SMPHttpClientSettings ();
    assertFalse (aSettings.isFollowRedirects ());
    assertFalse (aSettings.isCookieManagementEnabled ());
    assertFalse (aSettings.getClone ().isCookieManagementEnabled ());
  }

  @Test
  public void testGetClone ()
  {
    final SMPHttpClientSettings aSettings = new SMPHttpClientSettings ();
    aSettings.setMaxRetryAfter (Duration.ofSeconds (7));
    aSettings.setRetryCount (3);
    aSettings.setFollowRedirects (true);
    aSettings.setUserAgent ("test-agent");

    final SMPHttpClientSettings aClone = aSettings.getClone ();
    assertNotSame (aSettings, aClone);
    assertEquals (Duration.ofSeconds (7), aClone.getMaxRetryAfter ());
    assertEquals (3, aClone.getRetryCount ());
    assertTrue (aClone.isFollowRedirects ());
    assertEquals ("test-agent", aClone.getUserAgent ());

    // The clone is independent of the original
    aClone.setMaxRetryAfter (Duration.ofSeconds (1));
    aClone.setFollowRedirects (false);
    assertEquals (Duration.ofSeconds (7), aSettings.getMaxRetryAfter ());
    assertTrue (aSettings.isFollowRedirects ());
  }
}

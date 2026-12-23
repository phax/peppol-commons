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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.hc.client5.http.ClientProtocolException;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.ByteArrayEntity;
import org.apache.hc.core5.http.message.BasicClassicHttpResponse;
import org.junit.Test;

import com.helger.base.CGlobal;
import com.helger.smpclient.bdxr1.marshal.BDXR1MarshallerSignedServiceMetadataType;
import com.helger.smpclient.exception.SMPClientBadResponseException;
import com.helger.smpclient.exception.SMPClientException;
import com.helger.xsds.bdxr.smp1.SignedServiceMetadataType;

/**
 * Test class for class {@link SMPHttpResponseHandlerSigned}.
 *
 * @author Philip Helger
 */
public final class SMPHttpResponseHandlerSignedTest
{
  @Test
  public void testEmptyResponseContainsHttpDetails () throws IOException
  {
    // Like a firewall that answers with an empty HTML page
    final BasicClassicHttpResponse aResponse = new BasicClassicHttpResponse (200);
    aResponse.setEntity (new ByteArrayEntity (new byte [0], ContentType.create ("text/html", StandardCharsets.UTF_8)));

    final SMPHttpResponseHandlerSigned <SignedServiceMetadataType> aHandler = new SMPHttpResponseHandlerSigned <> (new BDXR1MarshallerSignedServiceMetadataType (),
                                                                                                                  null);
    try
    {
      aHandler.handleResponse (aResponse);
      fail ();
    }
    catch (final ClientProtocolException ex)
    {
      // Same conversion as in the SMP client
      final SMPClientException aConverted = AbstractGenericSMPClient.getConvertedException (ex);
      assertTrue (aConverted instanceof SMPClientBadResponseException);
      final SMPClientBadResponseException aBadResponse = (SMPClientBadResponseException) aConverted;
      assertTrue (aBadResponse.hasHttpStatusCode ());
      assertEquals (200, aBadResponse.getHttpStatusCode ());
      assertTrue (aBadResponse.hasContentType ());
      assertEquals ("text/html; charset=UTF-8", aBadResponse.getContentType ());
      assertEquals ("SMP server response content is empty/could not be read (HTTP status code 200, Content-Type 'text/html; charset=UTF-8')",
                    aBadResponse.getMessage ());
    }
  }

  @Test
  public void testNoContentType () throws IOException
  {
    final BasicClassicHttpResponse aResponse = new BasicClassicHttpResponse (200);
    aResponse.setEntity (new ByteArrayEntity (new byte [0], null));

    final SMPHttpResponseHandlerSigned <SignedServiceMetadataType> aHandler = new SMPHttpResponseHandlerSigned <> (new BDXR1MarshallerSignedServiceMetadataType (),
                                                                                                                  null);
    try
    {
      aHandler.handleResponse (aResponse);
      fail ();
    }
    catch (final ClientProtocolException ex)
    {
      final SMPClientBadResponseException aBadResponse = (SMPClientBadResponseException) ex.getCause ();
      assertEquals (200, aBadResponse.getHttpStatusCode ());
      assertFalse (aBadResponse.hasContentType ());
      assertNull (aBadResponse.getContentType ());
      assertEquals ("SMP server response content is empty/could not be read (HTTP status code 200, no Content-Type)",
                    aBadResponse.getMessage ());
    }
  }

  @Test
  public void testExceptionWithoutHttpDetails ()
  {
    final SMPClientBadResponseException ex = new SMPClientBadResponseException ("bla");
    assertFalse (ex.hasHttpStatusCode ());
    assertEquals (CGlobal.ILLEGAL_UINT, ex.getHttpStatusCode ());
    assertFalse (ex.hasContentType ());
    assertNull (ex.getContentType ());
  }
}

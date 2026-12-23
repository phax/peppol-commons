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
package com.helger.smpclient.exception;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.CGlobal;
import com.helger.base.string.StringHelper;

/**
 * This exception is thrown if the evaluation of the SMP response failed
 *
 * @author Philip Helger
 * @since 6.2.0
 */
public class SMPClientBadResponseException extends SMPClientException
{
  private final int m_nHttpStatusCode;
  private final String m_sContentType;

  public SMPClientBadResponseException (@NonNull final String sMessage)
  {
    super (sMessage);
    m_nHttpStatusCode = CGlobal.ILLEGAL_UINT;
    m_sContentType = null;
  }

  public SMPClientBadResponseException (@NonNull final String sMessage, @NonNull final Throwable aCause)
  {
    super (sMessage, aCause);
    m_nHttpStatusCode = CGlobal.ILLEGAL_UINT;
    m_sContentType = null;
  }

  /**
   * Constructor that adds the details of the HTTP response to the provided exception. The HTTP
   * status code and the Content-Type are appended to the message, the cause and the stack trace are
   * taken over from the source exception.
   *
   * @param aSource
   *        The source exception to take message, cause and stack trace from. May not be
   *        <code>null</code>.
   * @param nHttpStatusCode
   *        The HTTP status code of the SMP response.
   * @param sContentType
   *        The Content-Type of the SMP response. May be <code>null</code>.
   * @since 13.5.0
   */
  public SMPClientBadResponseException (@NonNull final SMPClientBadResponseException aSource,
                                        final int nHttpStatusCode,
                                        @Nullable final String sContentType)
  {
    super (aSource.getMessage () +
           " (HTTP status code " +
           nHttpStatusCode +
           ", " +
           (StringHelper.isEmpty (sContentType) ? "no Content-Type" : "Content-Type '" + sContentType + "'") +
           ")");
    if (aSource.getCause () != null)
      initCause (aSource.getCause ());
    setStackTrace (aSource.getStackTrace ());
    m_nHttpStatusCode = nHttpStatusCode;
    m_sContentType = sContentType;
  }

  /**
   * @return The HTTP status code of the SMP response or {@link CGlobal#ILLEGAL_UINT} if it is
   *         unknown.
   * @since 13.5.0
   */
  public final int getHttpStatusCode ()
  {
    return m_nHttpStatusCode;
  }

  /**
   * @return <code>true</code> if the HTTP status code of the SMP response is known.
   * @since 13.5.0
   */
  public final boolean hasHttpStatusCode ()
  {
    return m_nHttpStatusCode != CGlobal.ILLEGAL_UINT;
  }

  /**
   * @return The Content-Type of the SMP response. May be <code>null</code> if it is unknown or if
   *         the response contained none.
   * @since 13.5.0
   */
  @Nullable
  public final String getContentType ()
  {
    return m_sContentType;
  }

  /**
   * @return <code>true</code> if the Content-Type of the SMP response is known.
   * @since 13.5.0
   */
  public final boolean hasContentType ()
  {
    return StringHelper.isNotEmpty (m_sContentType);
  }
}

/*
 * Copyright (C) 2023-2026 Philip Helger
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
package com.helger.peppol.mlr;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.builder.IBuilder;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.ILogHandler;
import com.helger.base.string.StringHelper;

import oasis.names.specification.ubl.schema.xsd.commonaggregatecomponents_21.LineReferenceType;
import oasis.names.specification.ubl.schema.xsd.commonaggregatecomponents_21.LineResponseType;
import oasis.names.specification.ubl.schema.xsd.commonaggregatecomponents_21.ResponseType;
import oasis.names.specification.ubl.schema.xsd.commonaggregatecomponents_21.StatusType;
import oasis.names.specification.ubl.schema.xsd.commonbasiccomponents_21.DescriptionType;

/**
 * Builder for a single Line Response within a Peppol MLR. Fill all the mandatory fields and call
 * {@link #build()} at the end.
 *
 * @author Philip Helger
 * @deprecated Peppol MLR is phased out of Peppol in favour of Peppol MLS. According to the "Peppol
 *             MLR Deprecation and Phase-out Plan" v1.0.0 the phase-out starts on 2027-03-01 (T2),
 *             the MLR specification is deprecated on 2027-04-01 (T3) and MLR is fully retired on
 *             2027-05-01 (T4). From T4 onwards no MLR may be sent anymore. Use
 *             <code>PeppolMLSLineResponseBuilder</code> from the <code>peppol-mls</code> module
 *             instead.
 */
@NotThreadSafe
@Deprecated (forRemoval = true, since = "13.1.0")
@SuppressWarnings ("removal")
public class PeppolMLRLineResponseBuilder implements IBuilder <LineResponseType>
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PeppolMLRLineResponseBuilder.class);

  private ILogHandler m_aLogHandler = ILogHandler.createForLogger (LOGGER);

  private final EPeppolMLRResponseCode m_eResponseCode;
  private String m_sErrorField;
  private String m_sDescription;
  private EPeppolMLRStatusReasonCode m_eStatusReasonCode;

  @Deprecated (forRemoval = true, since = "13.1.0")
  public PeppolMLRLineResponseBuilder (@NonNull final EPeppolMLRResponseCode eResponseCode)
  {
    ValueEnforcer.notNull (eResponseCode, "ResponseCode");
    m_eResponseCode = eResponseCode;
  }

  /**
   * Set the name of the field that is under error. In case of a Schematron failure this should be
   * the "test" of the failed Schematron assertion.
   *
   * @param s
   *        Reference to the field under error
   * @return this for chaining
   */
  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder errorField (@Nullable final String s)
  {
    m_sErrorField = s;
    return this;
  }

  /**
   * Set the response text for this particular line. This should be a human readable text line the
   * error message referring to a specific field. In case of a Schematron failure, it might be the
   * text of the failed assertion.
   *
   * @param s
   *        Response text.
   * @return this for chaining
   */
  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder description (@Nullable final String s)
  {
    m_sDescription = s;
    return this;
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder statusReasonCodeBusinessRuleViolationFatal ()
  {
    return statusReasonCode (EPeppolMLRStatusReasonCode.BUSINESS_RULE_VIOLATION_FATAL);
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder statusReasonCodeBusinessRuleViolationWarning ()
  {
    return statusReasonCode (EPeppolMLRStatusReasonCode.BUSINESS_RULE_VIOLATION_WARNING);
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder statusReasonCodeSyntaxViolation ()
  {
    return statusReasonCode (EPeppolMLRStatusReasonCode.SYNTAX_VIOLATION);
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder statusReasonCode (@Nullable final EPeppolMLRStatusReasonCode e)
  {
    m_eStatusReasonCode = e;
    return this;
  }

  /**
   * @return The log handler that receives the messages of {@link #areAllFieldsSet(boolean)} and
   *         {@link #build()}. By default it logs to the logger of this class. Never
   *         <code>null</code>.
   * @since 13.2.2
   */
  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public ILogHandler logHandler ()
  {
    return m_aLogHandler;
  }

  /**
   * Set the log handler that receives the messages of {@link #areAllFieldsSet(boolean)} and
   * {@link #build()}. By default the messages are logged as warnings.
   *
   * @param aLogHandler
   *        The log handler to use. May not be <code>null</code>.
   * @return this for chaining
   * @since 13.2.2
   */
  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public PeppolMLRLineResponseBuilder logHandler (@NonNull final ILogHandler aLogHandler)
  {
    ValueEnforcer.notNull (aLogHandler, "LogHandler");
    m_aLogHandler = aLogHandler;
    return this;
  }

  @Deprecated (forRemoval = true, since = "13.2.2")
  public boolean areAllFieldsSet (final boolean bLogDetails)
  {
    return areAllFieldsSet (bLogDetails ? m_aLogHandler : ILogHandler.createNoOp ());
  }

  /**
   * Check if all mandatory fields are set and consistent.
   *
   * @param aLogHandler
   *        The log handler that receives a warning for each missing field. May not be
   *        <code>null</code>.
   * @return <code>true</code> if all mandatory fields are set, <code>false</code> otherwise.
   * @since 13.2.2
   */
  @Deprecated (forRemoval = true, since = "13.1.0")
  public boolean areAllFieldsSet (@NonNull final ILogHandler aLogHandler)
  {
    ValueEnforcer.notNull (aLogHandler, "LogHandler");
    // Enforced by XSD
    if (StringHelper.isEmpty (m_sErrorField))
    {
      aLogHandler.warn ("The LineResponse Error Field is missing");
      return false;
    }

    // Enforced by Schematron
    if (StringHelper.isEmpty (m_sDescription))
    {
      aLogHandler.warn ("The LineResponse Description is missing");
      return false;
    }

    // Enforced by Schematron
    if (m_eStatusReasonCode == null)
    {
      aLogHandler.warn ("The LineResponse Status Reason Code is missing");
      return false;
    }
    return true;
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public LineResponseType build ()
  {
    if (!areAllFieldsSet (m_aLogHandler))
      throw new IllegalStateException ("Not all MLR Line Response mandatory fields are set");

    final LineResponseType ret = new LineResponseType ();

    {
      final LineReferenceType aLineRef = new LineReferenceType ();
      aLineRef.setLineID (m_sErrorField);
      ret.setLineReference (aLineRef);
    }

    {
      final ResponseType aResponse = new ResponseType ();
      aResponse.setResponseCode (m_eResponseCode.getID ());
      aResponse.addDescription (new DescriptionType (m_sDescription));
      final StatusType aStatus = new StatusType ();
      aStatus.setStatusReasonCode (m_eStatusReasonCode.getID ());
      aResponse.addStatus (aStatus);
      ret.addResponse (aResponse);
    }

    return ret;
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public static PeppolMLRLineResponseBuilder acceptance ()
  {
    return new PeppolMLRLineResponseBuilder (EPeppolMLRResponseCode.ACCEPTANCE);
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public static PeppolMLRLineResponseBuilder acknowledging ()
  {
    return new PeppolMLRLineResponseBuilder (EPeppolMLRResponseCode.ACKNOWLEDGING);
  }

  @Deprecated (forRemoval = true, since = "13.1.0")
  @NonNull
  public static PeppolMLRLineResponseBuilder rejection ()
  {
    return new PeppolMLRLineResponseBuilder (EPeppolMLRResponseCode.REJECTION);
  }
}

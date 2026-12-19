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
package com.helger.smpclient.peppol;

import java.net.URI;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.Locale;
import java.util.function.Consumer;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.misc.ChangeNextMajorRelease;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.string.StringHelper;
import com.helger.base.wrapper.Wrapper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsSet;
import com.helger.datetime.helper.PDTFactory;
import com.helger.edelivery.sml.ISMLBase;
import com.helger.edelivery.smp.ISMPTransportProfile;
import com.helger.peppol.sml.ISMLInfo;
import com.helger.peppolid.CIdentifier;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.IProcessIdentifier;
import com.helger.peppolid.factory.IIdentifierFactory;
import com.helger.peppolid.factory.PeppolIdentifierFactory;
import com.helger.peppolid.peppol.PeppolIdentifierHelper;
import com.helger.peppolid.simple.doctype.SimpleDocumentTypeIdentifier;
import com.helger.peppolid.simple.participant.SimpleParticipantIdentifier;
import com.helger.security.certificate.CertificateDecodeHelper;
import com.helger.smpclient.exception.SMPClientBadRequestException;
import com.helger.smpclient.exception.SMPClientException;
import com.helger.smpclient.exception.SMPClientNotFoundException;
import com.helger.smpclient.exception.SMPClientSMPUnavailableException;
import com.helger.smpclient.exception.SMPClientUnauthorizedException;
import com.helger.smpclient.httpclient.AbstractGenericSMPClient;
import com.helger.smpclient.httpclient.SMPHttpResponseHandlerSigned;
import com.helger.smpclient.httpclient.SMPHttpResponseHandlerUnsigned;
import com.helger.smpclient.peppol.marshal.SMPMarshallerServiceGroupType;
import com.helger.smpclient.peppol.marshal.SMPMarshallerSignedServiceMetadataType;
import com.helger.smpclient.peppol.utils.W3CEndpointReferenceHelper;
import com.helger.smpclient.redirect.ISMPFollowRedirectCallback;
import com.helger.smpclient.url.ISMPURLProvider;
import com.helger.smpclient.url.SMPDNSResolutionException;
import com.helger.xsds.peppol.id1.ProcessIdentifierType;
import com.helger.xsds.peppol.smp1.EndpointType;
import com.helger.xsds.peppol.smp1.ProcessType;
import com.helger.xsds.peppol.smp1.RedirectType;
import com.helger.xsds.peppol.smp1.ServiceGroupType;
import com.helger.xsds.peppol.smp1.ServiceInformationType;
import com.helger.xsds.peppol.smp1.ServiceMetadataReferenceType;
import com.helger.xsds.peppol.smp1.ServiceMetadataType;
import com.helger.xsds.peppol.smp1.SignedServiceMetadataType;
import com.helger.xsds.xmldsig.X509DataType;

import jakarta.xml.bind.JAXBElement;

/**
 * This class is used for calling the Peppol SMP REST interface. This particular class only contains
 * the read-only methods including the ones defined in the Peppol SMP specification!
 *
 * @author Philip Helger
 */
@NotThreadSafe
@ChangeNextMajorRelease ("Make generic in IMPLTYPE, so that the fluent setters of subclasses return the subclass type")
public class SMPClientReadOnly extends AbstractGenericSMPClient <SMPClientReadOnly> implements
                               ISMPServiceGroupProvider,
                               ISMPExtendedServiceMetadataProvider
{
  public static final String URL_PART_COMPLETE = "complete";
  public static final String URL_PART_LIST = "list";
  public static final String URL_PART_SERVICES = "services";

  private static final LocalDate HTTPS_ALLOWED_DATE = PDTFactory.createLocalDate (2025, Month.NOVEMBER, 1);

  private static final Logger LOGGER = LoggerFactory.getLogger (SMPClientReadOnly.class);

  /**
   * Constructor with SML lookup
   *
   * @param aURLProvider
   *        The URL provider to be used. May not be <code>null</code>.
   * @param aParticipantIdentifier
   *        The participant identifier to be used. Required to build the SMP access URI.
   * @param aSMLInfo
   *        The SML to be used. Required to build the SMP access URI.
   * @throws SMPDNSResolutionException
   *         if DNS resolution fails
   * @see ISMPURLProvider#getSMPURIOfParticipant(IParticipantIdentifier, ISMLBase)
   */
  public SMPClientReadOnly (@NonNull final ISMPURLProvider aURLProvider,
                            @NonNull final IParticipantIdentifier aParticipantIdentifier,
                            @NonNull final ISMLInfo aSMLInfo) throws SMPDNSResolutionException
  {
    this (aURLProvider.getSMPURIOfParticipant (aParticipantIdentifier, aSMLInfo));
  }

  /**
   * Constructor with SML lookup
   *
   * @param aURLProvider
   *        The URL provider to be used. May not be <code>null</code>.
   * @param aParticipantIdentifier
   *        The participant identifier to be used. Required to build the SMP access URI.
   * @param sSMLZoneName
   *        The SML DNS zone name to be used. Required to build the SMP access URI. Must end with a
   *        trailing dot (".") and may neither be <code>null</code> nor empty to build a correct
   *        URL. May not start with "http://". Example: <code>sml.peppolcentral.org.</code>
   * @throws SMPDNSResolutionException
   *         if DNS resolution fails
   * @see ISMPURLProvider#getSMPURIOfParticipant(IParticipantIdentifier, String)
   */
  public SMPClientReadOnly (@NonNull final ISMPURLProvider aURLProvider,
                            @NonNull final IParticipantIdentifier aParticipantIdentifier,
                            @NonNull @Nonempty final String sSMLZoneName) throws SMPDNSResolutionException
  {
    this (aURLProvider.getSMPURIOfParticipant (aParticipantIdentifier, sSMLZoneName));
  }

  /**
   * Constructor with a direct SMP URL.<br>
   * Remember: must be HTTP and using port 80 only!
   *
   * @param aSMPHost
   *        The address of the SMP service. Must be port 80 and basic http only (no https!).
   *        Example: http://smpcompany.company.org
   */
  public SMPClientReadOnly (@NonNull final URI aSMPHost)
  {
    // Peppol limitations are only before 1.11.2025
    super (aSMPHost, PDTFactory.getCurrentLocalDate ().isBefore (HTTPS_ALLOWED_DATE));
    // Peppol identifier rules (e.g. case sensitive document type identifiers)
    setIdentifierFactory (PeppolIdentifierFactory.INSTANCE);
  }

  @NonNull
  public ServiceGroupType getServiceGroup (@NonNull final IParticipantIdentifier aServiceGroupID) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");

    final String sURI = getSMPHostURI () + aServiceGroupID.getURIPercentEncoded ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("SMPClient getServiceGroup@" + sURI);

    final HttpGet aRequest = new HttpGet (sURI);

    // Build the response marshaller
    final SMPMarshallerServiceGroupType aMarshaller = new SMPMarshallerServiceGroupType ();
    aMarshaller.setUseSchema (isXMLSchemaValidation ());
    customizeMarshaller (aMarshaller);

    final ServiceGroupType ret = executeGenericRequest (aRequest, new SMPHttpResponseHandlerUnsigned <> (aMarshaller));

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Received response: " + LogEscapeHelper.getEscaped (String.valueOf (ret)));

    return ret;
  }

  @Nullable
  public ServiceGroupType getServiceGroupOrNull (@NonNull final IParticipantIdentifier aServiceGroupID) throws SMPClientException
  {
    try
    {
      return getServiceGroup (aServiceGroupID);
    }
    catch (final SMPClientNotFoundException ex)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Found no ServiceGroup");
      return null;
    }
  }

  /**
   * Extract all parsable document types from the passed Service group. This method always uses
   * {@link PeppolIdentifierFactory} to parse the document type identifiers.
   *
   * @param aSG
   *        The service group to parse. May be <code>null</code>.
   * @return Never <code>null</code> but a maybe empty list.
   * @see #getAllDocumentTypes(ServiceGroupType, IIdentifierFactory, Consumer)
   * @since 8.0.4
   */
  @NonNull
  public static ICommonsList <IDocumentTypeIdentifier> getAllDocumentTypes (@Nullable final ServiceGroupType aSG)
  {
    return getAllDocumentTypes (aSG, PeppolIdentifierFactory.INSTANCE, null);
  }

  /**
   * Extract all parsable document types from the passed Service group. This method uses the
   * provided {@link IIdentifierFactory} to parse the document type identifiers.
   *
   * @param aSG
   *        The service group to parse. May be <code>null</code>.
   * @param aIdentifierFactory
   *        The identifier factory to be used. May not be <code>null</code>.
   * @param aUnhandledHrefHandler
   *        An optional consumer for Hrefs that could not be parsed into a document type identifier.
   *        May be <code>null</code>.
   * @return Never <code>null</code> but a maybe empty list.
   * @since 8.0.4
   */
  @NonNull
  public static ICommonsList <IDocumentTypeIdentifier> getAllDocumentTypes (@Nullable final ServiceGroupType aSG,
                                                                            @NonNull final IIdentifierFactory aIdentifierFactory,
                                                                            @Nullable final Consumer <String> aUnhandledHrefHandler)
  {
    ValueEnforcer.notNull (aIdentifierFactory, "IdentifierFactory");

    final ICommonsList <IDocumentTypeIdentifier> ret = new CommonsArrayList <> ();

    if (aSG != null && aSG.getParticipantIdentifier () != null && aSG.getServiceMetadataReferenceCollection () != null)
    {
      final String sPathStart1 = "/" +
                                 CIdentifier.getURIEncoded (aSG.getParticipantIdentifier ()) +
                                 '/' +
                                 URL_PART_SERVICES +
                                 '/';
      final String sPathStart2 = "/" +
                                 CIdentifier.getURIPercentEncoded (aSG.getParticipantIdentifier ()) +
                                 '/' +
                                 URL_PART_SERVICES +
                                 '/';
      for (final ServiceMetadataReferenceType aSMR : aSG.getServiceMetadataReferenceCollection ()
                                                        .getServiceMetadataReference ())
      {
        final String sOriginalHref = aSMR.getHref ();
        // Decoded href is important for unification
        final String sHref = CIdentifier.createPercentDecoded (sOriginalHref);

        boolean bSuccess = false;

        // Case insensitive "indexOf" here
        String sSearch = sPathStart1;
        int nPathStart = StringHelper.getIndexOfIgnoreCase (sHref, sSearch, Locale.US);
        if (nPathStart < 0)
        {
          sSearch = sPathStart2;
          nPathStart = StringHelper.getIndexOfIgnoreCase (sHref, sSearch, Locale.US);
        }

        if (nPathStart >= 0)
        {
          final String sDocType = sHref.substring (nPathStart + sSearch.length ());
          final IDocumentTypeIdentifier aDocType = aIdentifierFactory.parseDocumentTypeIdentifier (sDocType);
          if (aDocType != null)
          {
            // Found a document type
            ret.add (aDocType);
            bSuccess = true;
          }
        }

        if (!bSuccess)
        {
          // Failed to parse as doc type
          if (LOGGER.isDebugEnabled ())
            LOGGER.debug ("Failed to parse '" +
                          LogEscapeHelper.getEscaped (sOriginalHref) +
                          "' as a document type identifier");

          if (aUnhandledHrefHandler != null)
            aUnhandledHrefHandler.accept (sOriginalHref);
        }
      }
    }
    return ret;
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type. This
   * method does not do anything specific with wildcards or so. It simply queries the SMP with the
   * provided data.<br>
   * This is a specification compliant method.
   *
   * @param aServiceGroupID
   *        The service group id of the service metadata to get. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type of the service metadata to get. May not be <code>null</code>.
   * @param aFollowRedirectCallback
   *        The optional callback to be invoked in case of an SMP redirect. May be
   *        <code>null</code>.
   * @return A signed service metadata object. Never <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceMetadataOrNull(IParticipantIdentifier, IDocumentTypeIdentifier)
   * @since v10.4.3
   */
  @NonNull
  public SignedServiceMetadataType getServiceMetadata (@NonNull final IParticipantIdentifier aServiceGroupID,
                                                       @NonNull final IDocumentTypeIdentifier aDocumentTypeID,
                                                       @Nullable final ISMPFollowRedirectCallback aFollowRedirectCallback) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");

    final String sURI = getSMPHostURI () +
                        aServiceGroupID.getURIPercentEncoded () +
                        '/' +
                        URL_PART_SERVICES +
                        '/' +
                        aDocumentTypeID.getURIPercentEncoded ();

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("SMPClient getServiceMetadata@" + sURI);

    final boolean bXSDValidation = isXMLSchemaValidation ();
    final boolean bVerifySignature = isVerifySignature ();
    final KeyStore aTrustStore = getTrustStore ();

    if (bVerifySignature && aTrustStore == null)
      LOGGER.error ("Peppol SMP client Verify Signature is enabled, but no TrustStore is provided. This will not work.");

    SignedServiceMetadataType aMetadata;
    {
      final HttpGet aRequest = new HttpGet (sURI);

      // Build the response marshaller
      final SMPMarshallerSignedServiceMetadataType aMarshaller = new SMPMarshallerSignedServiceMetadataType ();
      aMarshaller.setUseSchema (bXSDValidation);
      customizeMarshaller (aMarshaller);

      // Deal with signed responses
      final SMPHttpResponseHandlerSigned <SignedServiceMetadataType> aResponseHandler = configureResponseHandler (new SMPHttpResponseHandlerSigned <> (aMarshaller,
                                                                                                                                                       aTrustStore));

      // Main execution
      aMetadata = executeGenericRequest (aRequest, aResponseHandler);

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Received response: " + LogEscapeHelper.getEscaped (String.valueOf (aMetadata)));
    }

    // Is a Redirect present?
    if (aMetadata.getServiceMetadata () != null && aMetadata.getServiceMetadata ().getRedirect () != null)
    {
      // If the Redirect element is present, then follow 1 redirect.
      final RedirectType aRedirect = aMetadata.getServiceMetadata ().getRedirect ();
      final boolean bWillFollow = isFollowSMPRedirects ();

      // Call callback (if provided)
      if (aFollowRedirectCallback != null)
        aFollowRedirectCallback.onFollowSMPRedirect (bWillFollow, aRedirect.getHref ());

      // Is it allowed to follow redirects
      if (bWillFollow)
      {
        // Follow the redirect
        LOGGER.info ("Following an SMP Redirect from '" +
                     sURI +
                     "' to '" +
                     LogEscapeHelper.getEscaped (aRedirect.getHref ()) +
                     "'");
        final HttpGet aRequest = new HttpGet (aRedirect.getHref ());

        // Create a new Marshaller to ensure customization is simple
        final SMPMarshallerSignedServiceMetadataType aMarshaller = new SMPMarshallerSignedServiceMetadataType ();
        aMarshaller.setUseSchema (bXSDValidation);
        customizeMarshaller (aMarshaller);

        // Deal with signed responses
        final SMPHttpResponseHandlerSigned <SignedServiceMetadataType> aResponseHandler = configureResponseHandler (new SMPHttpResponseHandlerSigned <> (aMarshaller,
                                                                                                                                                         aTrustStore));

        // Main execution
        aMetadata = executeGenericRequest (aRequest, aResponseHandler);

        // Check that the certificateUID is correct.
        boolean bCertificateSubjectFound = false;
        for (final Object aObj : aMetadata.getSignature ().getKeyInfo ().getContent ())
          if (aObj instanceof final JAXBElement <?> aContentElement)
          {
            final Object aInfoValue = aContentElement.getValue ();
            if (aInfoValue instanceof final X509DataType aX509Data)
            {
              // X509Data element
              if (containsRedirectSubject (aX509Data, aRedirect.getCertificateUID ()))
              {
                bCertificateSubjectFound = true;
                break;
              }
            }
          }

        if (!bCertificateSubjectFound)
          throw new SMPClientException ("The X509 certificate of the SMP Redirect did not contain the expected certificate subject.");
      }
      else
      {
        LOGGER.info ("An SMP Redirect was found, but following SMP redirects is disabled");
      }
    }

    if (aMetadata.getServiceMetadata () != null)
    {
      // Check that the SMP returned the requested identifiers (issue #73). This is important
      // because some SMPs resolve identifiers case insensitively, even though e.g. Peppol document
      // type identifiers are case sensitive.
      final ServiceInformationType aSI = aMetadata.getServiceMetadata ().getServiceInformation ();
      if (aSI != null)
      {
        checkServiceMetadataIdentifiers (aServiceGroupID,
                                         aSI.getParticipantIdentifier () == null ? null
                                                                                 : SimpleParticipantIdentifier.wrap (aSI.getParticipantIdentifier ()),
                                         aDocumentTypeID,
                                         aSI.getDocumentIdentifier () == null ? null
                                                                              : SimpleDocumentTypeIdentifier.wrap (aSI.getDocumentIdentifier ()));
      }
      else
      {
        // Redirects have nothing to check
      }
    }

    return aMetadata;
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type.<br>
   * This is a specification compliant method.
   *
   * @param aServiceGroupID
   *        The service group id of the service metadata to get. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type of the service metadata to get. May not be <code>null</code>.
   * @param aFollowRedirectCallback
   *        The optional callback to be invoked in case of an SMP redirect. May be
   *        <code>null</code>.
   * @return A signed service metadata object or <code>null</code> if no such registration is
   *         present. <code>null</code> is only returned if the SMP explicitly answered with HTTP
   *         404. If the SMP could not be contacted at all, an exception is thrown instead.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server could not be contacted. This is not the same as "not registered".
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceMetadata(IParticipantIdentifier, IDocumentTypeIdentifier)
   * @since v10.4.3
   */
  @Nullable
  public SignedServiceMetadataType getServiceMetadataOrNull (@NonNull final IParticipantIdentifier aServiceGroupID,
                                                             @NonNull final IDocumentTypeIdentifier aDocumentTypeID,
                                                             @Nullable final ISMPFollowRedirectCallback aFollowRedirectCallback) throws SMPClientException
  {
    try
    {
      return getServiceMetadata (aServiceGroupID, aDocumentTypeID, aFollowRedirectCallback);
    }
    catch (final SMPClientNotFoundException ex)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Found no ServiceMetadata");
      return null;
    }
  }

  private static boolean _hasSameContent (@NonNull final ProcessIdentifierType aPI1,
                                          @NonNull final IProcessIdentifier aPI2)
  {
    return EqualsHelper.equals (aPI1.getScheme (), aPI2.getScheme ()) &&
           EqualsHelper.equals (aPI1.getValue (), aPI2.getValue ());
  }

  /**
   * Extract the Endpoint from the signedServiceMetadata that matches the passed process ID and the
   * optional required transport profile. This method checks the validity of the endpoint at the
   * current point in time.
   *
   * @param aSignedServiceMetadata
   *        The signed service meta data object (e.g. from a call to
   *        {@link #getServiceMetadataOrNull(IParticipantIdentifier, IDocumentTypeIdentifier)} . May
   *        not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @see #getEndpoint(ServiceMetadataType, IProcessIdentifier, ISMPTransportProfile)
   * @see #getEndpointAt(SignedServiceMetadataType, IProcessIdentifier, ISMPTransportProfile,
   *      LocalDateTime)
   * @see #getEndpointAt(ServiceMetadataType, IProcessIdentifier, ISMPTransportProfile,
   *      LocalDateTime)
   */
  @Nullable
  public static EndpointType getEndpoint (@NonNull final SignedServiceMetadataType aSignedServiceMetadata,
                                          @NonNull final IProcessIdentifier aProcessID,
                                          @NonNull final ISMPTransportProfile aTransportProfile)
  {
    ValueEnforcer.notNull (aSignedServiceMetadata, "SignedServiceMetadata");
    return getEndpoint (aSignedServiceMetadata.getServiceMetadata (), aProcessID, aTransportProfile);
  }

  /**
   * Extract the Endpoint from the signedServiceMetadata that matches the passed process ID and the
   * optional required transport profile.
   *
   * @param aSignedServiceMetadata
   *        The signed service meta data object (e.g. from a call to
   *        {@link #getServiceMetadataOrNull(IParticipantIdentifier, IDocumentTypeIdentifier)} . May
   *        not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @param aCheckDT
   *        The date and time for when the endpoint is meant to be valid if the end point contains a
   *        ServiceActivationDate and/or a ServiceExpirationDate. May not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 8.7.3
   */
  @Nullable
  public static EndpointType getEndpointAt (@NonNull final SignedServiceMetadataType aSignedServiceMetadata,
                                            @NonNull final IProcessIdentifier aProcessID,
                                            @NonNull final ISMPTransportProfile aTransportProfile,
                                            @NonNull final LocalDateTime aCheckDT)
  {
    ValueEnforcer.notNull (aSignedServiceMetadata, "SignedServiceMetadata");
    return getEndpointAt (aSignedServiceMetadata.getServiceMetadata (), aProcessID, aTransportProfile, aCheckDT);
  }

  /**
   * Extract the Endpoint from the ServiceMetadata that matches the passed process ID and the
   * optional required transport profile. This method checks the validity of the endpoint at the
   * current point in time.
   *
   * @param aServiceMetadata
   *        The unsigned service meta data object. May not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 8.2.6
   */
  @Nullable
  public static EndpointType getEndpoint (@NonNull final ServiceMetadataType aServiceMetadata,
                                          @NonNull final IProcessIdentifier aProcessID,
                                          @NonNull final ISMPTransportProfile aTransportProfile)
  {
    return getEndpointAt (aServiceMetadata, aProcessID, aTransportProfile, PDTFactory.getCurrentLocalDateTime ());
  }

  /**
   * Check if the provided SMP endpoint is valid at the provided date and time. This is to ensure
   * the ServiceActionDate and ServiceExpirationDate values are honoured according to the changes in
   * the Peppol SMP 1.2.0 specification.
   *
   * @param aEndpoint
   *        The SMP endpoint to check. May not be <code>null</code>.
   * @param aCheckDT
   *        The date and time at which the check is performed. May not be <code>null</code>.
   * @return <code>true</code> if the endpoint is valid, <code>false</code> if not.
   * @since 8.7.3
   */
  public static boolean isEndpointValidAt (@NonNull final EndpointType aEndpoint, @NonNull final LocalDateTime aCheckDT)
  {
    ValueEnforcer.notNull (aEndpoint, "Endpoint");
    ValueEnforcer.notNull (aCheckDT, "CheckDT");

    // Check not before time
    final LocalDateTime aNotBefore = aEndpoint.getServiceActivationDateLocal ();
    if (aNotBefore != null)
    {
      if (aCheckDT.isBefore (aNotBefore))
      {
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("SMP endpoint activation date " + aNotBefore + " is after the check DT " + aCheckDT);
        return false;
      }
    }

    // Check not after time
    final LocalDateTime aNotAfter = aEndpoint.getServiceExpirationDateLocal ();
    if (aNotAfter != null)
    {
      if (aCheckDT.isAfter (aNotAfter))
      {
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("SMP endpoint expiration date " + aNotAfter + " is before the check DT " + aCheckDT);
        return false;
      }
    }

    return true;
  }

  /**
   * Extract the Endpoint from the ServiceMetadata that matches the passed process ID and the
   * optional required transport profile.
   *
   * @param aServiceMetadata
   *        The unsigned service meta data object. May not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @param aCheckDT
   *        The date and time for when the endpoint is meant to be valid if the end point contains a
   *        ServiceActivationDate and/or a ServiceExpirationDate. May not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 8.7.3
   */
  @Nullable
  public static EndpointType getEndpointAt (@NonNull final ServiceMetadataType aServiceMetadata,
                                            @NonNull final IProcessIdentifier aProcessID,
                                            @NonNull final ISMPTransportProfile aTransportProfile,
                                            @NonNull final LocalDateTime aCheckDT)
  {
    ValueEnforcer.notNull (aServiceMetadata, "ServiceMetadata");
    final ServiceInformationType aServiceInformation = aServiceMetadata.getServiceInformation ();
    if (aServiceInformation == null)
    {
      // It seems to be a redirect and not service information
      return null;
    }
    ValueEnforcer.notNull (aServiceInformation.getProcessList (), "ServiceMetadata.ServiceInformation.ProcessList");
    ValueEnforcer.notNull (aProcessID, "ProcessID");
    ValueEnforcer.notNull (aTransportProfile, "TransportProfile");
    ValueEnforcer.notNull (aCheckDT, "CheckDT");

    // Iterate all processes
    final ICommonsSet <String> aUsedProcessIDs = new CommonsHashSet <> ();
    for (final ProcessType aProcessType : aServiceInformation.getProcessList ().getProcess ())
    {
      final String sProcessID = CIdentifier.getURIEncoded (aProcessType.getProcessIdentifier ());
      if (!aUsedProcessIDs.add (sProcessID))
        LOGGER.warn ("The Process ID '" +
                     LogEscapeHelper.getEscaped (sProcessID) +
                     "' is contained more then once within a ServiceMetadataType");

      // Matches the requested one?
      if (_hasSameContent (aProcessType.getProcessIdentifier (), aProcessID))
      {
        // Filter all endpoints by required transport profile
        final ICommonsList <EndpointType> aRelevantEndpoints = new CommonsArrayList <> ();
        final ICommonsSet <String> aUsedTransportProfiles = new CommonsHashSet <> ();
        for (final EndpointType aEndpoint : aProcessType.getServiceEndpointList ().getEndpoint ())
        {
          final String sTransportProfile = aEndpoint.getTransportProfile ();
          if (!aUsedTransportProfiles.add (sTransportProfile))
            LOGGER.warn ("The Transport Profile '" +
                         LogEscapeHelper.getEscaped (sTransportProfile) +
                         "' is contained more then once within the Process '" +
                         LogEscapeHelper.getEscaped (sProcessID) +
                         "'");

          if (aTransportProfile.getID ().equals (sTransportProfile) && isEndpointValidAt (aEndpoint, aCheckDT))
            aRelevantEndpoints.add (aEndpoint);
        }

        // Exactly one endpoint must be valid at a given point in time - anything else is an SMP
        // misconfiguration
        if (aRelevantEndpoints.size () != 1)
        {
          LOGGER.warn ("Found " +
                       aRelevantEndpoints.size () +
                       " endpoints for process " +
                       aProcessID +
                       " and transport profile '" +
                       aTransportProfile.getID () +
                       "' valid at " +
                       aCheckDT +
                       (aRelevantEndpoints.isEmpty () ? ""
                                                      : ": " +
                                                        aRelevantEndpoints.toString () +
                                                        " - using the first one"));
        }

        // Use the first endpoint
        final EndpointType ret = aRelevantEndpoints.getFirstOrNull ();
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Found matching SMP endpoint: " + LogEscapeHelper.getEscaped (String.valueOf (ret)));
        return ret;
      }
    }

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Found no matching SMP endpoint");

    return null;
  }

  /**
   * Get the endpoint address URI from the provided SMP endpoint.
   *
   * @param aEndpoint
   *        The endpoint to be used. May be <code>null</code>.
   * @return <code>null</code> if the endpoint is <code>null</code> if the endpoint has no address
   *         URI.
   */
  @Nullable
  public static String getEndpointAddress (@Nullable final EndpointType aEndpoint)
  {
    return aEndpoint == null || aEndpoint.getEndpointReference () == null ? null
                                                                          : W3CEndpointReferenceHelper.getAddress (aEndpoint.getEndpointReference ());
  }

  /**
   * Get the certificate string from the provided SMP endpoint.
   *
   * @param aEndpoint
   *        The endpoint to be used. May be <code>null</code>.
   * @return <code>null</code> if the endpoint is <code>null</code> if the endpoint has no
   *         certificate.
   */
  @Nullable
  public static String getEndpointCertificateString (@Nullable final EndpointType aEndpoint)
  {
    return aEndpoint == null ? null : aEndpoint.getCertificate ();
  }

  /**
   * Get the certificate bytes from the specified endpoint.
   *
   * @param aEndpoint
   *        The endpoint to be used. May be <code>null</code>.
   * @return <code>null</code> if no such endpoint exists, or if the endpoint has no certificate
   * @throws CertificateException
   *         In case the conversion from byte to X509 certificate failed
   */
  @Nullable
  public static X509Certificate getEndpointCertificate (@Nullable final EndpointType aEndpoint) throws CertificateException
  {
    final String sCertString = getEndpointCertificateString (aEndpoint);
    return new CertificateDecodeHelper ().source (sCertString).pemEncoded (true).getDecodedOrThrow ();
  }

  @Nullable
  public SignedServiceMetadataType getSchemeSpecificServiceMetadata (@NonNull final IParticipantIdentifier aServiceGroupID,
                                                                     @NonNull final IDocumentTypeIdentifier aDocumentTypeID) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");

    // Resolve the actual document type ID based on scheme
    final String sSearchScheme = aDocumentTypeID.getScheme ();
    if (StringHelper.isEmpty (sSearchScheme))
    {
      LOGGER.error ("The provided Document Type ID has no scheme ID");
      return null;
    }

    switch (sSearchScheme)
    {
      case PeppolIdentifierHelper.DOCUMENT_TYPE_SCHEME_BUSDOX_DOCID_QNS:
        // Busdox exact match
        return getServiceMetadataOrNull (aServiceGroupID, aDocumentTypeID);
      case PeppolIdentifierHelper.DOCUMENT_TYPE_SCHEME_PEPPOL_DOCTYPE_WILDCARD:
        // Wildcard match (exact and best match)

        // 1. query all document types from SMP
        final ServiceGroupType aSMPServiceGroup = getServiceGroupOrNull (aServiceGroupID);
        if (aSMPServiceGroup == null)
          return null;

        // 2. Extract all document types from SMP result
        final ICommonsList <IDocumentTypeIdentifier> aSupportedDocTypes = getAllDocumentTypes (aSMPServiceGroup,
                                                                                               getIdentifierFactory (),
                                                                                               null);

        LOGGER.info ("Found " +
                     aSupportedDocTypes.size () +
                     " supported document types for '" +
                     aServiceGroupID.getURIEncoded () +
                     "'");

        // 3. Resolve exact or best matching wildcard registration
        final Wrapper <IDocumentTypeIdentifier> aMatchingDocType = new Wrapper <> ();
        if (PeppolWildcardSelector.findPeppolDoctypeWildcardMatch (aSupportedDocTypes,
                                                                   aDocumentTypeID,
                                                                   aMatchingDocType::set).isSuccess ())
        {
          LOGGER.info ("Found matching document type ID '" +
                       LogEscapeHelper.getEscaped (aMatchingDocType.get ().getURIEncoded ()) +
                       "' for '" +
                       aServiceGroupID.getURIEncoded () +
                       "'");

          // 4. Do the effective Service Metadata lookup
          return getServiceMetadataOrNull (aServiceGroupID, aMatchingDocType.get ());
        }

        LOGGER.error ("Failed to resolve Wildcard Best Match of '" +
                      aDocumentTypeID.getURIEncoded () +
                      "' in " +
                      LogEscapeHelper.getEscaped (aSupportedDocTypes.getAllMapped (IDocumentTypeIdentifier::getURIEncoded)
                                                                    .toString ()));
        return null;
      default:
        LOGGER.error ("The provided Document Type ID uses the unsupported scheme ID '" + sSearchScheme + "'");
        return null;
    }
  }

  @Nullable
  public SignedServiceMetadataType getSchemeSpecificServiceMetadataOrNull (@NonNull final IParticipantIdentifier aServiceGroupID,
                                                                           @NonNull final IDocumentTypeIdentifier aDocumentTypeID) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");

    // Resolve the actual document type ID based on scheme
    final String sSearchScheme = aDocumentTypeID.getScheme ();
    if (StringHelper.isEmpty (sSearchScheme))
    {
      LOGGER.error ("The provided Document Type ID has no scheme ID");
      return null;
    }

    switch (sSearchScheme)
    {
      case PeppolIdentifierHelper.DOCUMENT_TYPE_SCHEME_BUSDOX_DOCID_QNS:
        // Busdox exact match
        return getServiceMetadataOrNull (aServiceGroupID, aDocumentTypeID);
      case PeppolIdentifierHelper.DOCUMENT_TYPE_SCHEME_PEPPOL_DOCTYPE_WILDCARD:
        // Wildcard match (exact and best match)

        // 1. query all document types from SMP
        final ServiceGroupType aSMPServiceGroup = getServiceGroupOrNull (aServiceGroupID);
        if (aSMPServiceGroup == null)
          return null;

        // 2. Extract all document types from SMP result
        final ICommonsList <IDocumentTypeIdentifier> aSupportedDocTypes = getAllDocumentTypes (aSMPServiceGroup,
                                                                                               getIdentifierFactory (),
                                                                                               null);

        LOGGER.info ("Found " +
                     aSupportedDocTypes.size () +
                     " supported document types for '" +
                     aServiceGroupID.getURIEncoded () +
                     "'");

        // 3. Resolve exact or best matching wildcard registration
        final Wrapper <IDocumentTypeIdentifier> aMatchingDocType = new Wrapper <> ();
        if (PeppolWildcardSelector.findPeppolDoctypeWildcardMatch (aSupportedDocTypes,
                                                                   aDocumentTypeID,
                                                                   aMatchingDocType::set).isSuccess ())
        {
          LOGGER.info ("Found matching document type ID '" +
                       LogEscapeHelper.getEscaped (aMatchingDocType.get ().getURIEncoded ()) +
                       "' for '" +
                       aServiceGroupID.getURIEncoded () +
                       "'");

          // 4. Do the effective Service Metadata lookup
          return getServiceMetadataOrNull (aServiceGroupID, aMatchingDocType.get ());
        }

        LOGGER.error ("Failed to resolve Wildcard Best Match of '" +
                      aDocumentTypeID.getURIEncoded () +
                      "' in " +
                      LogEscapeHelper.getEscaped (aSupportedDocTypes.getAllMapped (IDocumentTypeIdentifier::getURIEncoded)
                                                                    .toString ()));
        return null;
      default:
        LOGGER.error ("The provided Document Type ID uses the unsupported scheme ID '" + sSearchScheme + "'");
        return null;
    }
  }

  /**
   * Returns a service group. A service group references to the service metadata.
   *
   * @param aURLProvider
   *        The URL provider to be used. May not be <code>null</code>.
   * @param aSMLInfo
   *        The SML object to be used
   * @param aServiceGroupID
   *        The service group id corresponding to the service group which one wants to get.
   * @return The service group
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPDNSResolutionException
   *         If DNS resolution fails
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  @NonNull
  public static ServiceGroupType getServiceGroupByDNS (@NonNull final ISMPURLProvider aURLProvider,
                                                       @NonNull final ISMLInfo aSMLInfo,
                                                       @NonNull final IParticipantIdentifier aServiceGroupID) throws SMPClientException, SMPDNSResolutionException
  {
    return new SMPClientReadOnly (aURLProvider, aServiceGroupID, aSMLInfo).getServiceGroup (aServiceGroupID);
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type.
   *
   * @param aURLProvider
   *        The URL provider to be used. May not be <code>null</code>.
   * @param aSMLInfo
   *        The SML object to be used
   * @param aServiceGroupID
   *        The service group id of the service metadata to get.
   * @param aDocumentTypeID
   *        The document type of the service metadata to get.
   * @return A signed service metadata object.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPDNSResolutionException
   *         if DNS resolution fails
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  @NonNull
  public static SignedServiceMetadataType getServiceRegistrationByDNS (@NonNull final ISMPURLProvider aURLProvider,
                                                                       @NonNull final ISMLInfo aSMLInfo,
                                                                       @NonNull final IParticipantIdentifier aServiceGroupID,
                                                                       @NonNull final IDocumentTypeIdentifier aDocumentTypeID) throws SMPClientException, SMPDNSResolutionException
  {
    return new SMPClientReadOnly (aURLProvider, aServiceGroupID, aSMLInfo).getServiceMetadata (aServiceGroupID,
                                                                                               aDocumentTypeID);
  }
}

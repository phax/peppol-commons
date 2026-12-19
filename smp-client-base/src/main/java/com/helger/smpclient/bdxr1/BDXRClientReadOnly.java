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
package com.helger.smpclient.bdxr1;

import java.net.URI;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.time.LocalDateTime;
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
import com.helger.base.log.LogEscapeHelper;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.helper.PDTFactory;
import com.helger.edelivery.sml.ISMLBase;
import com.helger.edelivery.smp.ISMPTransportProfile;
import com.helger.peppolid.CIdentifier;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.IProcessIdentifier;
import com.helger.peppolid.bdxr.smp1.BDXR1IdentifierHelper;
import com.helger.peppolid.factory.BDXR1IdentifierFactory;
import com.helger.peppolid.factory.IIdentifierFactory;
import com.helger.security.certificate.CertificateDecodeHelper;
import com.helger.smpclient.bdxr1.marshal.BDXR1MarshallerServiceGroupType;
import com.helger.smpclient.bdxr1.marshal.BDXR1MarshallerSignedServiceMetadataType;
import com.helger.smpclient.exception.SMPClientBadRequestException;
import com.helger.smpclient.exception.SMPClientException;
import com.helger.smpclient.exception.SMPClientNotFoundException;
import com.helger.smpclient.exception.SMPClientUnauthorizedException;
import com.helger.smpclient.httpclient.AbstractGenericSMPClient;
import com.helger.smpclient.httpclient.SMPHttpResponseHandlerSigned;
import com.helger.smpclient.httpclient.SMPHttpResponseHandlerUnsigned;
import com.helger.smpclient.redirect.ISMPFollowRedirectCallback;
import com.helger.smpclient.url.ISMPURLProvider;
import com.helger.smpclient.url.SMPDNSResolutionException;
import com.helger.xsds.bdxr.smp1.EndpointType;
import com.helger.xsds.bdxr.smp1.ProcessType;
import com.helger.xsds.bdxr.smp1.RedirectType;
import com.helger.xsds.bdxr.smp1.ServiceGroupType;
import com.helger.xsds.bdxr.smp1.ServiceInformationType;
import com.helger.xsds.bdxr.smp1.ServiceMetadataReferenceType;
import com.helger.xsds.bdxr.smp1.ServiceMetadataType;
import com.helger.xsds.bdxr.smp1.SignedServiceMetadataType;
import com.helger.xsds.xmldsig.X509DataType;

import jakarta.xml.bind.JAXBElement;

/**
 * This class is used for calling the OASIS BDXR SMP v1 REST interface. This class only contains the
 * read-only methods defined in the SMP specification and nothing else.
 * <p>
 * Note: this class is also licensed under Apache 2 license, as it was not part of the original
 * implementation
 * </p>
 *
 * @author Philip Helger
 */
@NotThreadSafe
@ChangeNextMajorRelease ("Make generic in IMPLTYPE, so that the fluent setters of subclasses return the subclass type")
public class BDXRClientReadOnly extends AbstractGenericSMPClient <BDXRClientReadOnly> implements
                                IBDXRServiceGroupProvider,
                                IBDXRExtendedServiceMetadataProvider
{
  public static final String URL_PART_SERVICES = "services";

  private static final Logger LOGGER = LoggerFactory.getLogger (BDXRClientReadOnly.class);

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
   *         If DNS resolution failed
   * @see ISMPURLProvider#getSMPURIOfParticipant(IParticipantIdentifier, ISMLBase)
   */
  public BDXRClientReadOnly (@NonNull final ISMPURLProvider aURLProvider,
                             @NonNull final IParticipantIdentifier aParticipantIdentifier,
                             @NonNull final ISMLBase aSMLInfo) throws SMPDNSResolutionException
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
   *         if DNS resolution failed
   * @see ISMPURLProvider#getSMPURIOfParticipant(IParticipantIdentifier, String)
   */
  public BDXRClientReadOnly (@NonNull final ISMPURLProvider aURLProvider,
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
  public BDXRClientReadOnly (@NonNull final URI aSMPHost)
  {
    super (aSMPHost, false);
    // OASIS BDXR SMP v1 identifier rules
    setIdentifierFactory (BDXR1IdentifierFactory.INSTANCE);
  }

  /**
   * Returns a service group. A service group references to the service metadata. This is a
   * specification compliant method.
   *
   * @param aServiceGroupID
   *        The service group id corresponding to the service group which one wants to get.
   * @return The service group. Never <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientNotFoundException
   *         The service group id did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceGroupOrNull(IParticipantIdentifier)
   */
  @NonNull
  public ServiceGroupType getServiceGroup (@NonNull final IParticipantIdentifier aServiceGroupID) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");

    final String sURI = getSMPHostURI () + aServiceGroupID.getURIPercentEncoded ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("BDXRClient getServiceGroup@" + sURI);

    final HttpGet aRequest = new HttpGet (sURI);

    final BDXR1MarshallerServiceGroupType aMarshaller = new BDXR1MarshallerServiceGroupType ();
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
   * Extract all parsable document types from the passed Service group.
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
                                 BDXR1IdentifierHelper.getURIEncoded (aSG.getParticipantIdentifier ()) +
                                 "/services/";
      final String sPathStart2 = "/" +
                                 BDXR1IdentifierHelper.getURIPercentEncoded (aSG.getParticipantIdentifier ()) +
                                 "/services/";
      for (final ServiceMetadataReferenceType aSMR : aSG.getServiceMetadataReferenceCollection ()
                                                        .getServiceMetadataReference ())
      {
        final String sOriginalHref = aSMR.getHref ();
        // Decoded href is important for unification
        final String sHref = CIdentifier.createPercentDecoded (sOriginalHref);

        boolean bSuccess = false;

        // Find one or the other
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
          if (aUnhandledHrefHandler != null)
            aUnhandledHrefHandler.accept (sOriginalHref);
        }
      }
    }

    return ret;
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type. This
   * is a specification compliant method.
   *
   * @param aServiceGroupID
   *        The service group id of the service metadata to get. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type of the service metadata to get. May not be <code>null</code>.
   * @return A signed service metadata object. Never <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientNotFoundException
   *         The service group id or document type did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceMetadataOrNull(IParticipantIdentifier, IDocumentTypeIdentifier)
   * @since v8.0.0
   */
  @NonNull
  public SignedServiceMetadataType getServiceMetadata (@NonNull final IParticipantIdentifier aServiceGroupID,
                                                       @NonNull final IDocumentTypeIdentifier aDocumentTypeID) throws SMPClientException
  {
    return getServiceMetadata (aServiceGroupID, aDocumentTypeID, null);
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type. This
   * is a specification compliant method.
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
   * @throws SMPClientNotFoundException
   *         The service group id or document type did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceMetadataOrNull(IParticipantIdentifier, IDocumentTypeIdentifier)
   * @since v10.5.0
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
      LOGGER.debug ("BDXRClient getServiceRegistration@" + sURI);

    final boolean bXSDValidation = isXMLSchemaValidation ();
    final boolean bVerifySignature = isVerifySignature ();
    final KeyStore aTrustStore = getTrustStore ();

    if (bVerifySignature && aTrustStore == null)
      LOGGER.error ("BDXR SMP client Verify Signature is enabled, but no TrustStore is provided. This will not work.");

    SignedServiceMetadataType aMetadata;
    {
      final HttpGet aRequest = new HttpGet (sURI);

      final BDXR1MarshallerSignedServiceMetadataType aMarshaller = new BDXR1MarshallerSignedServiceMetadataType ();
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

    // If the Redirect element is present, then follow 1 redirect.
    if (aMetadata.getServiceMetadata () != null && aMetadata.getServiceMetadata ().getRedirect () != null)
    {
      final RedirectType aRedirect = aMetadata.getServiceMetadata ().getRedirect ();
      final boolean bWillFollow = isFollowSMPRedirects ();

      // Call callback (if provided)
      if (aFollowRedirectCallback != null)
        aFollowRedirectCallback.onFollowSMPRedirect (bWillFollow, aRedirect.getHref ());

      // Is it allowed to follow redirects
      if (bWillFollow)
      {
        // Follow the redirect
        LOGGER.info ("Following a redirect from '" +
                     sURI +
                     "' to '" +
                     LogEscapeHelper.getEscaped (aRedirect.getHref ()) +
                     "'");
        final HttpGet aRequest = new HttpGet (aRedirect.getHref ());

        // Create a new Marshaller to make sure customization is easy
        final BDXR1MarshallerSignedServiceMetadataType aMarshaller = new BDXR1MarshallerSignedServiceMetadataType ();
        aMarshaller.setUseSchema (bXSDValidation);
        customizeMarshaller (aMarshaller);

        // Deal with signed responses
        final SMPHttpResponseHandlerSigned <SignedServiceMetadataType> aResponseHandler = configureResponseHandler (new SMPHttpResponseHandlerSigned <> (aMarshaller,
                                                                                                                                                         aTrustStore));

        // Main execution
        aMetadata = executeGenericRequest (aRequest, aResponseHandler);

        // Check that the certificateUID is correct
        boolean bCertificateSubjectFound = false;
        for (final Object aObj : aMetadata.getSignature ().getKeyInfo ().getContent ())
          if (aObj instanceof final JAXBElement <?> aContentElement)
          {
            final Object aInfoValue = aContentElement.getValue ();
            if (aInfoValue instanceof final X509DataType aX509Data)
            {
              if (containsRedirectSubject (aX509Data, aRedirect.getCertificateUID ()))
              {
                bCertificateSubjectFound = true;
                break;
              }
            }
          }

        if (!bCertificateSubjectFound)
          throw new SMPClientException ("The X509 certificate did not contain a certificate subject.");
      }
      else
      {
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Following SMP redirects is disabled");
      }
    }

    if (aMetadata.getServiceMetadata () != null)
    {
      // Check that the SMP returned the requested identifiers (issue #73)
      final ServiceInformationType aSI = aMetadata.getServiceMetadata ().getServiceInformation ();
      if (aSI != null)
      {
        checkServiceMetadataIdentifiers (aServiceGroupID,
                                         aSI.getParticipantIdentifier () == null ? null
                                                                                 : BDXR1IdentifierHelper.wrapAsSimpleParticipantIdentifier (aSI.getParticipantIdentifier ()),
                                         aDocumentTypeID,
                                         aSI.getDocumentIdentifier () == null ? null
                                                                              : BDXR1IdentifierHelper.wrapAsSimpleDocumentTypeIdentifier (aSI.getDocumentIdentifier ()));
      }
    }

    return aMetadata;
  }

  /**
   * Gets a signed service metadata object given by its service group id and its document type. This
   * is a specification compliant method.
   *
   * @param aServiceGroupID
   *        The service group id of the service metadata to get. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type of the service metadata to get. May not be <code>null</code>.
   * @param aFollowRedirectCallback
   *        The optional callback to be invoked in case of an SMP redirect. May be
   *        <code>null</code>.
   * @return A signed service metadata object or <code>null</code> if no such registration is
   *         present.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #getServiceMetadata(IParticipantIdentifier, IDocumentTypeIdentifier,
   *      ISMPFollowRedirectCallback)
   * @since v10.5.0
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
   * @return <code>null</code> if no matching endpoint was found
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
   * optional required transport profile, and that is valid at the provided date and time.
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
   *        The date and time for which the endpoint is meant to be valid, if the endpoint contains
   *        a <code>ServiceActivationDate</code> and/or a <code>ServiceExpirationDate</code>. May
   *        not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 13.1.0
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
   * optional required transport profile.
   *
   * @param aServiceMetadata
   *        The unsigned service meta data object. May not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 8.2.6
   * @see #getEndpointAt(ServiceMetadataType, IProcessIdentifier, ISMPTransportProfile,
   *      LocalDateTime)
   */
  @Nullable
  public static EndpointType getEndpoint (@NonNull final ServiceMetadataType aServiceMetadata,
                                          @NonNull final IProcessIdentifier aProcessID,
                                          @NonNull final ISMPTransportProfile aTransportProfile)
  {
    return getEndpointAt (aServiceMetadata, aProcessID, aTransportProfile, PDTFactory.getCurrentLocalDateTime ());
  }

  /**
   * Check if the provided SMP endpoint is valid at the provided date and time. In OASIS BDXR SMP v1
   * the elements <code>ServiceActivationDate</code> and <code>ServiceExpirationDate</code> are of
   * the XML Schema type <code>xs:dateTime</code>. Both are treated as <b>inclusive</b>.
   *
   * @param aEndpoint
   *        The SMP endpoint to check. May not be <code>null</code>.
   * @param aCheckDT
   *        The date and time at which the check is performed. May not be <code>null</code>.
   * @return <code>true</code> if the endpoint is valid at the provided date and time,
   *         <code>false</code> if not.
   * @since 13.1.0
   */
  public static boolean isEndpointValidAt (@NonNull final EndpointType aEndpoint, @NonNull final LocalDateTime aCheckDT)
  {
    ValueEnforcer.notNull (aEndpoint, "Endpoint");
    ValueEnforcer.notNull (aCheckDT, "CheckDT");

    // Check not before time - inclusive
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

    // Check not after time - inclusive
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
   * optional required transport profile, and that is valid at the provided date and time.
   *
   * @param aServiceMetadata
   *        The unsigned service meta data object. May not be <code>null</code>.
   * @param aProcessID
   *        The process identifier to be looked up. May not be <code>null</code> .
   * @param aTransportProfile
   *        The required transport profile to be used. May not be <code>null</code>.
   * @param aCheckDT
   *        The date and time for which the endpoint is meant to be valid, if the endpoint contains
   *        a <code>ServiceActivationDate</code> and/or a <code>ServiceExpirationDate</code>. May
   *        not be <code>null</code>.
   * @return <code>null</code> if no matching endpoint was found
   * @since 13.1.0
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
    for (final ProcessType aProcessType : aServiceInformation.getProcessList ().getProcess ())
    {
      // Matches the requested one?
      if (BDXR1IdentifierHelper.wrapAsSimpleProcessIdentifier (aProcessType.getProcessIdentifier ())
                               .hasSameContent (aProcessID))
      {
        // Filter endpoints by required transport profile and validity
        final ICommonsList <EndpointType> aRelevantEndpoints = new CommonsArrayList <> ();
        for (final EndpointType aEndpoint : aProcessType.getServiceEndpointList ().getEndpoint ())
          if (aTransportProfile.getID ().equals (aEndpoint.getTransportProfile ()) &&
              isEndpointValidAt (aEndpoint, aCheckDT))
            aRelevantEndpoints.add (aEndpoint);

        if (aRelevantEndpoints.size () != 1)
        {
          LOGGER.warn ("Found " +
                       aRelevantEndpoints.size () +
                       " endpoints for process " +
                       aProcessID +
                       " and transport profile " +
                       aTransportProfile.getID () +
                       " valid at " +
                       aCheckDT +
                       (aRelevantEndpoints.isEmpty () ? ""
                                                      : ": " +
                                                        aRelevantEndpoints.toString () +
                                                        " - using the first one"));
        }

        // Use the first endpoint or null
        final EndpointType ret = aRelevantEndpoints.getFirstOrNull ();

        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Found matching endpoint: " + LogEscapeHelper.getEscaped (String.valueOf (ret)));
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
    return aEndpoint == null ? null : aEndpoint.getEndpointURI ();
  }

  /**
   * Get the certificate bytes from the provided SMP endpoint.
   *
   * @param aEndpoint
   *        The endpoint to be used. May be <code>null</code>.
   * @return <code>null</code> if the endpoint is <code>null</code> if the endpoint has no
   *         certificate.
   * @since 7.0.6
   */
  @Nullable
  public static byte [] getEndpointCertificateBytes (@Nullable final EndpointType aEndpoint)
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
    final byte [] aCertBytes = getEndpointCertificateBytes (aEndpoint);
    return new CertificateDecodeHelper ().source (aCertBytes).pemEncoded (false).getDecodedOrThrow ();
  }

  /**
   * Get the certificate bytes from the specified endpoint.
   *
   * @param aEndpoint
   *        The endpoint to be used. May be <code>null</code>.
   * @return <code>null</code> if no such endpoint exists, or if the endpoint has no certificate or
   *         if the certificate is invalid.
   * @since 8.1.2
   */
  @Nullable
  public static X509Certificate getEndpointCertificateOrNull (@Nullable final EndpointType aEndpoint)
  {
    try
    {
      return getEndpointCertificate (aEndpoint);
    }
    catch (final CertificateException ex)
    {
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
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientNotFoundException
   *         The service group id did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @throws SMPDNSResolutionException
   *         if DNS resolution fails
   */
  @NonNull
  public static ServiceGroupType getServiceGroupByDNS (@NonNull final ISMPURLProvider aURLProvider,
                                                       @NonNull final ISMLBase aSMLInfo,
                                                       @NonNull final IParticipantIdentifier aServiceGroupID) throws SMPClientException, SMPDNSResolutionException
  {
    return new BDXRClientReadOnly (aURLProvider, aServiceGroupID, aSMLInfo).getServiceGroup (aServiceGroupID);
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
   * @throws SMPClientUnauthorizedException
   *         A HTTP Forbidden was received, should not happen.
   * @throws SMPClientNotFoundException
   *         The service group id or document type did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @throws SMPDNSResolutionException
   *         if DNS resolution fails
   */
  @NonNull
  public static SignedServiceMetadataType getServiceRegistrationByDNS (@NonNull final ISMPURLProvider aURLProvider,
                                                                       @NonNull final ISMLBase aSMLInfo,
                                                                       @NonNull final IParticipantIdentifier aServiceGroupID,
                                                                       @NonNull final IDocumentTypeIdentifier aDocumentTypeID) throws SMPClientException, SMPDNSResolutionException
  {
    return new BDXRClientReadOnly (aURLProvider, aServiceGroupID, aSMLInfo).getServiceMetadata (aServiceGroupID,
                                                                                                aDocumentTypeID);
  }
}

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
package com.helger.smpclient.bdxr2;

import java.net.URI;
import java.util.List;

import org.apache.hc.client5.http.classic.methods.HttpDelete;
import org.apache.hc.client5.http.classic.methods.HttpPut;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.edelivery.sml.ISMLBase;
import com.helger.http.CHttpHeader;
import com.helger.http.IHttpClientCredentials;
import com.helger.peppolid.IDocumentTypeIdentifier;
import com.helger.peppolid.IParticipantIdentifier;
import com.helger.peppolid.bdxr.smp2.BDXR2IdentifierHelper;
import com.helger.peppolid.bdxr.smp2.participant.BDXR2ParticipantIdentifier;
import com.helger.smpclient.bdxr2.marshal.BDXR2MarshallerServiceGroup;
import com.helger.smpclient.bdxr2.marshal.BDXR2MarshallerServiceMetadata;
import com.helger.smpclient.exception.SMPClientBadRequestException;
import com.helger.smpclient.exception.SMPClientException;
import com.helger.smpclient.exception.SMPClientNotFoundException;
import com.helger.smpclient.exception.SMPClientSMPUnavailableException;
import com.helger.smpclient.exception.SMPClientUnauthorizedException;
import com.helger.smpclient.httpclient.SMPHttpResponseHandlerWriteOperations;
import com.helger.smpclient.url.ISMPURLProvider;
import com.helger.smpclient.url.SMPDNSResolutionException;
import com.helger.xsds.bdxr.smp2.ServiceGroupType;
import com.helger.xsds.bdxr.smp2.ServiceMetadataType;
import com.helger.xsds.bdxr.smp2.ac.EndpointType;
import com.helger.xsds.bdxr.smp2.ac.ProcessMetadataType;
import com.helger.xsds.bdxr.smp2.ac.RedirectType;
import com.helger.xsds.bdxr.smp2.bc.IDType;
import com.helger.xsds.bdxr.smp2.bc.ParticipantIDType;

/**
 * This class is used for calling the OASIS BDXR SMP v2 REST interface. This particular class also
 * contains the non-standard writing methods. It inherits all reading methods from
 * {@link BDXR2ClientReadOnly}.
 * <p>
 * The writing methods are non-standard because the OASIS BDXR SMP v2 specification defines no write
 * interface at all. They target the management API of <b>phoss SMP</b>, and that API serves the
 * write operations at the <b>root</b> of the SMP - <b>not</b> below
 * {@link BDXR2ClientReadOnly#PATH_OASIS_BDXR_SMP_2}, which is the path of the reading interface. A
 * <code>PUT</code> or <code>DELETE</code> below that path is answered with
 * <code>405 Allow: OPTIONS, GET, HEAD, POST</code>. {@code BDXR2ClientTest} measures both halves,
 * because the difference between the two is not visible from the paths alone.
 * </p>
 * <p>
 * Note: this class is also licensed under Apache 2 license, as it was not part of the original
 * implementation
 * </p>
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class BDXR2Client extends BDXR2ClientReadOnly
{
  /**
   * The value of <code>SMPVersionID</code> this client writes. The element is mandatory per the XML
   * Schema (<code>minOccurs="1"</code>), so a document without it does not pass the schema
   * validation that is on by default.
   */
  public static final String SMP_VERSION_ID = "2.0";

  private static final Logger LOGGER = LoggerFactory.getLogger (BDXR2Client.class);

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
  public BDXR2Client (@NonNull final ISMPURLProvider aURLProvider,
                      @NonNull final IParticipantIdentifier aParticipantIdentifier,
                      @NonNull final ISMLBase aSMLInfo) throws SMPDNSResolutionException
  {
    super (aURLProvider, aParticipantIdentifier, aSMLInfo);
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
  public BDXR2Client (@NonNull final ISMPURLProvider aURLProvider,
                      @NonNull final IParticipantIdentifier aParticipantIdentifier,
                      @NonNull @Nonempty final String sSMLZoneName) throws SMPDNSResolutionException
  {
    super (aURLProvider, aParticipantIdentifier, sSMLZoneName);
  }

  /**
   * Constructor with a direct SMP URL.<br>
   * Remember: must be HTTP and using port 80 only!
   *
   * @param aSMPHost
   *        The address of the SMP service. Must be port 80 and basic http only (no https!).
   *        Example: http://smpcompany.company.org
   */
  public BDXR2Client (@NonNull final URI aSMPHost)
  {
    super (aSMPHost);
  }

  /**
   * Saves a service group. The meta data references should not be set and are not used.
   *
   * @param aServiceGroup
   *        The service group to save. May not be <code>null</code>.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token). May not be <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientNotFoundException
   *         A HTTP Not Found was received. This can happen if the service was not found.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  public void saveServiceGroup (@NonNull final ServiceGroupType aServiceGroup,
                                @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroup, "ServiceGroup");
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final String sBody = new BDXR2MarshallerServiceGroup ().setUseSchema (isXMLSchemaValidation ())
                                                           .getAsString (aServiceGroup);
    if (sBody == null)
      throw new IllegalArgumentException ("Failed to serialize ServiceGroup: " + aServiceGroup);

    // No PATH_OASIS_BDXR_SMP_2 here - see the class comment: that is the reading path
    final String sURI = getSMPHostURI () +
                        BDXR2IdentifierHelper.getURIPercentEncoded (aServiceGroup.getParticipantID ());
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("BDXR2Client saveServiceGroup@" + sURI);

    final HttpPut aRequest = new HttpPut (sURI);
    aRequest.addHeader (CHttpHeader.AUTHORIZATION, aCredentials.getRequestValue ());
    aRequest.setEntity (new StringEntity (sBody, CONTENT_TYPE_TEXT_XML));
    executeGenericRequest (aRequest, new SMPHttpResponseHandlerWriteOperations ());
  }

  /**
   * Saves a service group. The meta data references should not be set and are not used.
   *
   * @param aParticipantID
   *        The participant identifier for which the service group is to save.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token).
   * @return The created {@link ServiceGroupType} object.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientNotFoundException
   *         A HTTP Not Found was received. This can happen if the service was not found.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  @NonNull
  public ServiceGroupType saveServiceGroup (@NonNull final IParticipantIdentifier aParticipantID,
                                            @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aParticipantID, "ParticipantID");
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final ServiceGroupType aServiceGroup = new ServiceGroupType ();
    // Mandatory per the XML Schema - without it the ServiceGroup does not pass the schema
    // validation of the marshaller and never reaches the SMP
    aServiceGroup.setSMPVersionID (SMP_VERSION_ID);
    aServiceGroup.setParticipantID (new BDXR2ParticipantIdentifier (aParticipantID.getScheme (),
                                                                    aParticipantID.getValue ()));
    saveServiceGroup (aServiceGroup, aCredentials);
    return aServiceGroup;
  }

  /**
   * Deletes a service group given by its service group id.
   *
   * @param aServiceGroupID
   *        The service group id of the service group to delete. May not be <code>null</code>.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token). May not be <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  public void deleteServiceGroup (@NonNull final IParticipantIdentifier aServiceGroupID,
                                  @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final String sURI = getSMPHostURI () + aServiceGroupID.getURIPercentEncoded ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("BDXR2Client deleteServiceGroup@" + sURI);

    final HttpDelete aRequest = new HttpDelete (sURI);
    aRequest.addHeader (CHttpHeader.AUTHORIZATION, aCredentials.getRequestValue ());
    executeGenericRequest (aRequest, new SMPHttpResponseHandlerWriteOperations ());
  }

  private void _saveServiceInformation (@NonNull final ServiceMetadataType aServiceMetadata,
                                        @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    final String sBody = new BDXR2MarshallerServiceMetadata ().setUseSchema (isXMLSchemaValidation ())
                                                              .getAsString (aServiceMetadata);
    if (sBody == null)
      throw new IllegalArgumentException ("Failed to serialize ServiceMetadata: " + aServiceMetadata);

    final String sURI = getSMPHostURI () +
                        BDXR2IdentifierHelper.getURIPercentEncoded (aServiceMetadata.getParticipantID ()) +
                        '/' +
                        URL_PART_SERVICES +
                        '/' +
                        BDXR2IdentifierHelper.getURIPercentEncoded (aServiceMetadata.getID ());
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("BDXR2Client saveServiceRegistration@" + sURI);

    final HttpPut aRequest = new HttpPut (sURI);
    aRequest.addHeader (CHttpHeader.AUTHORIZATION, aCredentials.getRequestValue ());
    aRequest.setEntity (new StringEntity (sBody, CONTENT_TYPE_TEXT_XML));
    executeGenericRequest (aRequest, new SMPHttpResponseHandlerWriteOperations ());
  }

  /**
   * Saves a service information data object.
   *
   * @param aServiceGroupID
   *        The service group ID to use. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type ID to use. May not be <code>null</code>.
   * @param aEndpoints
   *        The endpoints to the created or updated. May not be <code>null</code>.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token). May not be <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #saveServiceRedirect(ParticipantIDType, IDType, RedirectType, IHttpClientCredentials)
   */
  public void saveServiceEndpoints (@NonNull final ParticipantIDType aServiceGroupID,
                                    @NonNull final IDType aDocumentTypeID,
                                    @NonNull final List <EndpointType> aEndpoints,
                                    @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");
    ValueEnforcer.notNull (aEndpoints, "Endpoints");
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final ServiceMetadataType aServiceMetadata = new ServiceMetadataType ();
    aServiceMetadata.setSMPVersionID (SMP_VERSION_ID);
    aServiceMetadata.setID (aDocumentTypeID);
    aServiceMetadata.setParticipantID (aServiceGroupID);

    final ProcessMetadataType aPM = new ProcessMetadataType ();
    aPM.getEndpoint ().addAll (aEndpoints);
    aServiceMetadata.addProcessMetadata (aPM);

    _saveServiceInformation (aServiceMetadata, aCredentials);
  }

  /**
   * Saves a redirect data object.
   *
   * @param aServiceGroupID
   *        The service group ID to use. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type ID to use. May not be <code>null</code>.
   * @param aRedirect
   *        The redirect to be saved. May not be <code>null</code>.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token). May not be <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   * @see #saveServiceEndpoints(ParticipantIDType, IDType, List, IHttpClientCredentials)
   */
  public void saveServiceRedirect (@NonNull final ParticipantIDType aServiceGroupID,
                                   @NonNull final IDType aDocumentTypeID,
                                   @NonNull final RedirectType aRedirect,
                                   @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");
    ValueEnforcer.notNull (aRedirect, "Redirect");
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final ServiceMetadataType aServiceMetadata = new ServiceMetadataType ();
    aServiceMetadata.setSMPVersionID (SMP_VERSION_ID);
    aServiceMetadata.setID (aDocumentTypeID);
    aServiceMetadata.setParticipantID (aServiceGroupID);

    final ProcessMetadataType aPM = new ProcessMetadataType ();
    aPM.setRedirect (aRedirect);
    aServiceMetadata.addProcessMetadata (aPM);

    _saveServiceInformation (aServiceMetadata, aCredentials);
  }

  /**
   * Deletes a service meta data object given by its service group id and its document type.
   *
   * @param aServiceGroupID
   *        The service group id of the service meta data to delete. May not be <code>null</code>.
   * @param aDocumentTypeID
   *        The document type of the service meta data to delete. May not be <code>null</code>.
   * @param aCredentials
   *        The credentials to use (e.g. Basic Auth or Bearer token). May not be <code>null</code>.
   * @throws SMPClientException
   *         in case something goes wrong
   * @throws SMPClientUnauthorizedException
   *         The provided credentials were not correct.
   * @throws SMPClientSMPUnavailableException
   *         The SMP server of the participant could not be contacted.
   * @throws SMPClientNotFoundException
   *         The service group id or document types did not exist.
   * @throws SMPClientBadRequestException
   *         The request was not well formed.
   */
  public void deleteServiceRegistration (@NonNull final IParticipantIdentifier aServiceGroupID,
                                         @NonNull final IDocumentTypeIdentifier aDocumentTypeID,
                                         @NonNull final IHttpClientCredentials aCredentials) throws SMPClientException
  {
    ValueEnforcer.notNull (aServiceGroupID, "ServiceGroupID");
    ValueEnforcer.notNull (aDocumentTypeID, "DocumentTypeID");
    ValueEnforcer.notNull (aCredentials, "Credentials");

    final String sURI = getSMPHostURI () +
                        aServiceGroupID.getURIPercentEncoded () +
                        '/' +
                        URL_PART_SERVICES +
                        '/' +
                        aDocumentTypeID.getURIPercentEncoded ();
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("BDXR2Client deleteServiceRegistration@" + sURI);

    final HttpDelete aRequest = new HttpDelete (sURI);
    aRequest.addHeader (CHttpHeader.AUTHORIZATION, aCredentials.getRequestValue ());
    executeGenericRequest (aRequest, new SMPHttpResponseHandlerWriteOperations ());
  }
}

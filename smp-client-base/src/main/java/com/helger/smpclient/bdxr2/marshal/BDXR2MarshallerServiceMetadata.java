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
package com.helger.smpclient.bdxr2.marshal;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.resource.ClassPathResource;
import com.helger.xsds.bdxr.smp2.CBDXRSMP2;
import com.helger.xsds.bdxr.smp2.ObjectFactory;
import com.helger.xsds.bdxr.smp2.ServiceMetadataType;

/**
 * OASIS BDXR SMP v2 ServiceMetadata marshaller
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class BDXR2MarshallerServiceMetadata extends AbstractBDXR2Marshaller <ServiceMetadataType>
{
  private static final ICommonsList <ClassPathResource> XSDS = CBDXRSMP2.getAllXSDResourceServiceMetadata ();

  /**
   * Constructor with validation enabled by default. Use {@link #setUseSchema(boolean)} to change
   * this.
   *
   * @since 9.0.5
   */
  public BDXR2MarshallerServiceMetadata ()
  {
    super (ServiceMetadataType.class, XSDS, new ObjectFactory ()::createServiceMetadata);
  }
}

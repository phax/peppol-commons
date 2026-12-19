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
package com.helger.smpclient.phosssmp;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.convert.IMicroTypeConverter;
import com.helger.xml.microdom.convert.MicroTypeConverter;

/**
 * This class is internally used to convert {@link SGCustomPropertyList} from and to XML. Copied
 * from phoss SMP.
 *
 * @author Philip Helger
 * @since 13.2.0
 */
@Immutable
public final class SGCustomPropertyListMicroTypeConverter implements IMicroTypeConverter <SGCustomPropertyList>
{
  /** The XML element name of the list, as used by the phoss SMP REST API */
  public static final String ELEMENT_CUSTOM_PROPERTIES = "customproperties";
  private static final String ELEMENT_CUSTOM_PROPERTY = "customproperty";

  @NonNull
  public IMicroElement convertToMicroElement (@NonNull final SGCustomPropertyList aValue,
                                              @Nullable final String sNamespaceURI,
                                              @NonNull @Nonempty final String sTagName)
  {
    final IMicroElement aElement = new MicroElement (sNamespaceURI, sTagName);
    for (final SGCustomProperty aItem : aValue)
      aElement.addChild (MicroTypeConverter.convertToMicroElement (aItem, sNamespaceURI, ELEMENT_CUSTOM_PROPERTY));
    return aElement;
  }

  @NonNull
  public SGCustomPropertyList convertToNative (@NonNull final IMicroElement aElement)
  {
    final SGCustomPropertyList ret = new SGCustomPropertyList ();
    for (final IMicroElement eChild : aElement.getAllChildElements (ELEMENT_CUSTOM_PROPERTY))
    {
      final SGCustomProperty aCustomProperty = MicroTypeConverter.convertToNative (eChild, SGCustomProperty.class);
      if (aCustomProperty != null && ret.add (aCustomProperty).isUnchanged ())
        throw new IllegalStateException ("Another Custom Property with the name '" +
                                         aCustomProperty.getName () +
                                         "' is already contained in the list.");
    }
    return ret;
  }
}

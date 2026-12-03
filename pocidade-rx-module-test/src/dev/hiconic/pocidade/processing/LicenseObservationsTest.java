// SPDX-License-Identifier: Apache-2.0
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     https://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
package dev.hiconic.pocidade.processing;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.List;
import dev.hiconic.pocidade.model.api.LicenseCategory;
import dev.hiconic.pocidade.model.ImportLicenseExpectation;
public class LicenseObservationsTest {
 @Test public void classifiesRecognizedDeclarationsConservatively(){assertEquals("Apache-2.0",LicenseObservations.classify("The Apache Software License, Version 2.0","https://www.apache.org/licenses/LICENSE-2.0.txt",null).getIdentifier());assertEquals(LicenseCategory.copyleft,LicenseObservations.classify("LGPL-2.1-only",null,null).getCategory());assertEquals(LicenseCategory.restricted,LicenseObservations.classify("Non-commercial use only",null,null).getCategory());assertEquals(LicenseCategory.proprietary,LicenseObservations.classify("Proprietary",null,null).getCategory());assertEquals(LicenseCategory.missing,LicenseObservations.classify(null,null,null).getCategory());}
 @Test public void conflictingOrCombinedDeclarationsAreNotGuessed(){var conflict=LicenseObservations.classify("MIT","https://www.apache.org/licenses/LICENSE-2.0",null);assertNull(conflict.getIdentifier());assertEquals(LicenseCategory.unknown,conflict.getCategory());assertEquals(LicenseCategory.unknown,LicenseObservations.classify("MIT OR Something Custom",null,null).getCategory());var family=LicenseObservations.classify("GNU Lesser General Public License",null,null);assertNull(family.getIdentifier());assertEquals(LicenseCategory.copyleft,family.getCategory());}
 @Test public void expectationsProduceReviewWarningsRatherThanInventingLicenseChoices(){var mit=LicenseObservations.classify("MIT",null,"g:a#1");var gpl=LicenseObservations.classify("GPL-3.0-only",null,null);assertFalse(LicenseObservations.warning(List.of(mit,gpl),ImportLicenseExpectation.openSource));assertTrue(LicenseObservations.warning(List.of(mit,gpl),ImportLicenseExpectation.permissive));assertTrue(LicenseObservations.warning(List.of(LicenseObservations.classify(null,null,null)),ImportLicenseExpectation.any));assertEquals("g:a#1",mit.getDeclaredBy());}
}

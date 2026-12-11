/*
 * Copyright 2023 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package navigation

import base.SpecBase
import controllers.changeContactDetails.routes as changeRoutes
import controllers.individual.routes.*
import controllers.organisation.routes.*
import controllers.routes
import generators.{Generators, UserAnswersGenerator}
import helpers.JsonFixtures.*
import models.*
import models.ReporterType.*
import org.scalacheck.Arbitrary.arbitrary
import org.scalatest.prop.TableDrivenPropertyChecks
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks
import pages.*
import pages.changeContactDetails.{IndividualEmailPage, IndividualHavePhonePage, IndividualPhonePage}
import pages.provideContactDetails.*
import uk.gov.hmrc.domain.Nino

import java.time.{Clock, LocalDate}

class NormalRoutesNavigatorSpec extends SpecBase with TableDrivenPropertyChecks with Generators with UserAnswersGenerator {

  val navigator = new Navigator

  "Navigator" - {

    "in Normal mode" - {

      "must go from a page that doesn't exist in the route map to Index" in {

        case object UnknownPage extends Page
        navigator.nextPage(UnknownPage, NormalMode, UserAnswers("id")) mustBe routes.IndexController.onPageLoad
      }

      "must go to journey recovery when the required answer is missing" in {
        val pages = Table(
          "page",
          IndDateOfBirthPage,
          RegisteredAddressInUKPage,
          HaveTradingNamePage,
          ContactHavePhonePage,
          HaveSecondContactPage,
          SecondContactHavePhonePage,
          IndDoYouHaveNINumberPage,
          IndWhereDoYouLivePage,
          IsThisYourAddressPage,
          IndContactHavePhonePage
        )

        forAll(pages) {
          page => navigator.nextPage(page, NormalMode, emptyUserAnswers) mustBe routes.JourneyRecoveryController.onPageLoad()
        }
      }

      "must go from ReporterTypePage to IndDoYouHaveNINumberPage for Individual reporter" in {

        val userAnswers = emptyUserAnswers.set(ReporterTypePage, Individual).success.value
        navigator.nextPage(ReporterTypePage, NormalMode, userAnswers) mustBe IndDoYouHaveNINumberController.onPageLoad(NormalMode)
      }

      "must go from DoYouHaveNINumberPage to WhatIsYourNINumberPage for Individual reporter if have Nino" in {

        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, true)
          .success
          .value
        navigator.nextPage(IndDoYouHaveNINumberPage, NormalMode, userAnswers) mustBe IndWhatIsYourNINumberController.onPageLoad(NormalMode)
      }

      "must go from IndDoYouHaveNINumberPage to IndContactNamePage for Individual reporter if no Nino" in {

        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, false)
          .success
          .value
        navigator.nextPage(IndDoYouHaveNINumberPage, NormalMode, userAnswers) mustBe IndWhatIsYourNameController.onPageLoad(NormalMode)

      }

      "must go from whatIsNINumberPage to WhatIsYourNamePage if have Nino" in {

        val userAnswers = emptyUserAnswers
          .set(IndWhatIsYourNINumberPage, Nino("CC123456C"))
          .success
          .value
        navigator.nextPage(IndWhatIsYourNINumberPage, NormalMode, userAnswers) mustBe IndContactNameController.onPageLoad(NormalMode)
      }

      "must go from IndContactNamePage to IndDateOfBirthPage" in {

        val userAnswers = emptyUserAnswers
          .set(IndContactNamePage, Name(FirstName, LastName))
          .success
          .value

        navigator.nextPage(IndContactNamePage, NormalMode, userAnswers) mustBe IndDateOfBirthController.onPageLoad(NormalMode)
      }

      "must go from IndDateOfBirthPage to IndIdentityConfirmedPage if Nino" in {

        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, true)
          .success
          .value

        navigator.nextPage(IndDateOfBirthPage, NormalMode, userAnswers) mustBe IndIdentityConfirmedController.onPageLoad(NormalMode)
      }

      "must go from IndDateOfBirthPage to IndWhereDoYouLivePage if no Nino" in {

        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, false)
          .success
          .value

        navigator.nextPage(IndDateOfBirthPage, NormalMode, userAnswers) mustBe IndWhereDoYouLiveController.onPageLoad(NormalMode)
      }

      val organisationReporterTypes = TableDrivenPropertyChecks.Table(
        "orgReporterTypes",
        ReporterType.orgReporterTypes: _*
      )

      forAll(organisationReporterTypes) {
        reporterType =>
          s"must go from ReporterTypePage to RegisteredAddressInUKPage for $reporterType reporter" in {

            val userAnswers = emptyUserAnswers.set(ReporterTypePage, reporterType).success.value
            navigator.nextPage(ReporterTypePage, NormalMode, userAnswers) mustBe RegisteredAddressInUKController.onPageLoad(NormalMode)
          }
      }

      "must go from ReporterTypePage to JourneyRecoveryPage when reporterType is not answered" in {

        navigator.nextPage(ReporterTypePage, NormalMode, emptyUserAnswers) mustBe controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from RegisteredAddressInUKPage to WhatIsYourUTRPage when user answers yes" in {
        val userAnswers = emptyUserAnswers.set(RegisteredAddressInUKPage, true).success.value
        navigator.nextPage(RegisteredAddressInUKPage, NormalMode, userAnswers) mustBe controllers.organisation.routes.WhatIsYourUTRController
          .onPageLoad(NormalMode)
      }

      "must go from RegisteredAddressInUKPage to DoYouHaveUniqueTaxPayerReferencePage when user answers no" in {

        val userAnswers = emptyUserAnswers.set(RegisteredAddressInUKPage, false).success.value
        navigator.nextPage(
          RegisteredAddressInUKPage,
          NormalMode,
          userAnswers
        ) mustBe controllers.routes.DoYouHaveUniqueTaxPayerReferenceController.onPageLoad(NormalMode)
      }

      forAll(Table("reporterType", ReporterType.values: _*)) {
        reporterType =>
          s"must go from DoYouHaveUniqueTaxPayerReferencePage to WhatIsYourUTRPage for $reporterType reporter having a UTR" in {
            val userAnswers = emptyUserAnswers
              .withPage(ReporterTypePage, reporterType)
              .withPage(DoYouHaveUniqueTaxPayerReferencePage, true)

            navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, userAnswers) mustBe controllers.organisation.routes.WhatIsYourUTRController
              .onPageLoad(NormalMode)
          }
      }

      "must go from DoYouHaveUniqueTaxPayerReferencePage to IndDoYouHaveNINumberPage for Sole trader with no UTR" in {
        val userAnswers = emptyUserAnswers
          .withPage(ReporterTypePage, Sole)
          .withPage(DoYouHaveUniqueTaxPayerReferencePage, false)

        navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, userAnswers) mustBe IndDoYouHaveNINumberController.onPageLoad(NormalMode)
      }

      forAll(organisationReporterTypes) {
        reporterType =>
          s"must go from DoYouHaveUniqueTaxPayerReferencePage to BusinessNameWithoutIDPage for $reporterType reporter with no UTR" in {

            val userAnswers = emptyUserAnswers
              .set(ReporterTypePage, reporterType)
              .success
              .value
              .set(DoYouHaveUniqueTaxPayerReferencePage, false)
              .success
              .value

            navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, userAnswers) mustBe BusinessNameWithoutIDController.onPageLoad(NormalMode)
          }
      }

      "must go from DoYouHaveUniqueTaxPayerReferencePage to JourneyRecoveryPage when DoYouHaveUniqueTaxPayerReference and ReporterType are not answered" in {
        navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, emptyUserAnswers) mustBe controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from DoYouHaveUniqueTaxPayerReferencePage to JourneyRecoveryPage when ReporterType is not answered" in {

        val userAnswers = emptyUserAnswers.set(DoYouHaveUniqueTaxPayerReferencePage, false).success.value

        navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, userAnswers) mustBe controllers.routes.JourneyRecoveryController.onPageLoad()
      }

      forAll(organisationReporterTypes) {
        reporterType =>
          s"must go from DoYouHaveUniqueTaxPayerReferencePage to JourneyRecoveryPage when only reporterType is answered as $reporterType" in {

            val userAnswers = emptyUserAnswers.set(ReporterTypePage, reporterType).success.value

            navigator.nextPage(DoYouHaveUniqueTaxPayerReferencePage, NormalMode, userAnswers) mustBe controllers.routes.JourneyRecoveryController.onPageLoad()
          }
      }

      "must ask for the sole trader's name after the UTR" in {
        val answers = emptyUserAnswers.withPage(ReporterTypePage, Sole)
        navigator.nextPage(WhatIsYourUTRPage, NormalMode, answers) mustBe WhatIsYourNameController.onPageLoad(NormalMode)
      }

      "must ask for the business name for a limited company after the UTR" in {
        val answers = emptyUserAnswers.withPage(ReporterTypePage, LimitedCompany)
        navigator.nextPage(WhatIsYourUTRPage, NormalMode, answers) mustBe BusinessNameController.onPageLoad(NormalMode)
      }

      "must confirm the business after WhatIsYourNamePage" in {
        navigator.nextPage(WhatIsYourNamePage, NormalMode, emptyUserAnswers) mustBe IsThisYourBusinessController.onPageLoad(NormalMode)
      }

      "must confirm the business after BusinessNamePage" in {
        navigator.nextPage(BusinessNamePage, NormalMode, emptyUserAnswers) mustBe IsThisYourBusinessController.onPageLoad(NormalMode)
      }

      "must continue the Sole contact journey after a non-UK business address even with saved contact details" in {
        val answers = emptyUserAnswers
          .withPage(ReporterTypePage, Sole)
          .withPage(IndContactEmailPage, "sole@example.com")
        navigator.nextPage(NonUKBusinessAddressWithoutIDPage, NormalMode, answers) mustBe IndContactEmailController.onPageLoad(NormalMode)
      }

      "must continue the LimitedCompany contact journey after a non-UK business address even with saved contact details" in {
        val answers = emptyUserAnswers
          .withPage(ReporterTypePage, LimitedCompany)
          .withPage(ContactNamePage, "Alex Smith")
        navigator.nextPage(NonUKBusinessAddressWithoutIDPage, NormalMode, answers) mustBe routes.YourContactDetailsController.onPageLoad(NormalMode)
      }

      "must recover after a non-UK business address when the reporter type is missing" in {
        navigator.nextPage(NonUKBusinessAddressWithoutIDPage, NormalMode, emptyUserAnswers) mustBe routes.JourneyRecoveryController.onPageLoad()
      }

      "must go from BusinessNameWithoutIDPage to HaveTradingNamePage" in {

        navigator.nextPage(BusinessNameWithoutIDPage, NormalMode, emptyUserAnswers) mustBe HaveTradingNameController.onPageLoad(NormalMode)
      }

      "must go from HaveTradingNamePage to BusinessTradingNameWithoutIDPage when user answers yes" in {

        val userAnswers = emptyUserAnswers.set(HaveTradingNamePage, true).success.value
        navigator.nextPage(HaveTradingNamePage, NormalMode, userAnswers) mustBe BusinessTradingNameWithoutIDController.onPageLoad(NormalMode)
      }

      "must go from HaveTradingNamePage to BusinessAddressWithoutIDPage when user answers no" in {

        val userAnswers = emptyUserAnswers.set(HaveTradingNamePage, false).success.value
        navigator.nextPage(HaveTradingNamePage, NormalMode, userAnswers) mustBe NonUKBusinessAddressWithoutIDController.onPageLoad(NormalMode)
      }

      "must go from BusinessTradingNameWithoutIDPage to BusinessAddressWithoutIDPage" in {

        navigator.nextPage(BusinessTradingNameWithoutIDPage, NormalMode, emptyUserAnswers) mustBe NonUKBusinessAddressWithoutIDController.onPageLoad(NormalMode)
      }

      "must go from YourContactDetailsPage to ContactNamePage" in {

        navigator.nextPage(YourContactDetailsPage, NormalMode, UserAnswers("id")) mustBe ContactNameController.onPageLoad(NormalMode)
      }

      "must go from ContactNamePage to ContactEmailPage" in {

        navigator.nextPage(ContactNamePage, NormalMode, emptyUserAnswers) mustBe ContactEmailController.onPageLoad(NormalMode)
      }

      "must go from ContactEmailPage to ContactHavePhonePage when user answers yes" in {

        val userAnswers = emptyUserAnswers.set(ContactEmailPage, "test@email").success.value
        navigator.nextPage(ContactEmailPage, NormalMode, userAnswers) mustBe ContactHavePhoneController.onPageLoad(NormalMode)
      }

      "must go from ContactHavePhonePage to ContactPhonePage when user answers yes" in {

        val userAnswers = emptyUserAnswers.set(ContactHavePhonePage, true).success.value
        navigator.nextPage(ContactHavePhonePage, NormalMode, userAnswers) mustBe ContactPhoneController.onPageLoad(NormalMode)
      }

      "must go from ContactHavePhonePage to HaveSecondContactPage when user answers no" in {

        val userAnswers = emptyUserAnswers.set(ContactHavePhonePage, false).success.value
        navigator.nextPage(ContactHavePhonePage, NormalMode, userAnswers) mustBe HaveSecondContactController.onPageLoad(NormalMode)
      }

      "must go from ContactPhonePage to HaveSecondContactPage" in {

        navigator.nextPage(ContactPhonePage, NormalMode, emptyUserAnswers) mustBe HaveSecondContactController.onPageLoad(NormalMode)
      }

      "must ask for the second contact name when adding another contact" in {
        val answers = emptyUserAnswers.withPage(HaveSecondContactPage, true)
        navigator.nextPage(HaveSecondContactPage, NormalMode, answers) mustBe SecondContactNameController.onPageLoad(NormalMode)
      }

      "must go to Check Your Answers when no second contact is needed" in {
        val answers = emptyUserAnswers.withPage(HaveSecondContactPage, false)
        navigator.nextPage(HaveSecondContactPage, NormalMode, answers) mustBe routes.CheckYourAnswersController.onPageLoad()
      }

      "must go from SecondContactNamePage to SecondContactEmailPage" in {

        val userAnswers = emptyUserAnswers.set(SecondContactNamePage, "value").success.value
        navigator.nextPage(SecondContactNamePage, NormalMode, userAnswers) mustBe SecondContactEmailController.onPageLoad(NormalMode)
      }

      "must go from SecondContactEmailPage to SecondContactHavePhonePage" in {

        navigator.nextPage(SecondContactEmailPage, NormalMode, emptyUserAnswers) mustBe SecondContactHavePhoneController.onPageLoad(NormalMode)
      }

      "must go from SecondContactHavePhonePage to SecondContactPhonePage when user answers yes" in {

        val userAnswers = emptyUserAnswers.set(SecondContactHavePhonePage, true).success.value
        navigator.nextPage(SecondContactHavePhonePage, NormalMode, userAnswers) mustBe SecondContactPhoneController.onPageLoad(NormalMode)
      }

      "must go from SecondContactHavePhonePage to CheckYourAnswersPage when user answers no" in {

        val userAnswers = emptyUserAnswers.set(SecondContactHavePhonePage, false).success.value
        navigator.nextPage(SecondContactHavePhonePage, NormalMode, userAnswers) mustBe controllers.routes.CheckYourAnswersController.onPageLoad()
      }

      "must go from SecondContactPhonePage to CheckYourAnswersPage" in {

        val userAnswers = emptyUserAnswers.set(SecondContactPhonePage, "123456789").success.value
        navigator.nextPage(SecondContactPhonePage, NormalMode, userAnswers) mustBe routes.CheckYourAnswersController.onPageLoad()
      }
      "must ask for the individual contact email after RegistrationInfoPage" in {
        navigator.nextPage(RegistrationInfoPage, NormalMode, emptyUserAnswers) mustBe IndContactEmailController.onPageLoad(NormalMode)
      }

      "must ask for the individual contact email after IndUKAddressWithoutIdPage" in {
        navigator.nextPage(IndUKAddressWithoutIdPage, NormalMode, emptyUserAnswers) mustBe IndContactEmailController.onPageLoad(NormalMode)
      }

      "must continue from IndividualEmailPage to IndividualHavePhone" in {
        navigator.nextPage(IndividualEmailPage, NormalMode, emptyUserAnswers) mustBe changeRoutes.IndividualHavePhoneController.onPageLoad(NormalMode)
      }

      "must continue from IndividualHavePhonePage to IndividualPhone" in {
        val answers = emptyUserAnswers.withPage(IndividualHavePhonePage, true)
        navigator.nextPage(IndividualHavePhonePage, NormalMode, answers) mustBe changeRoutes.IndividualPhoneController.onPageLoad(NormalMode)
      }

      "must continue from IndividualPhonePage to ChangeIndividualContactDetails" in {
        navigator.nextPage(IndividualPhonePage, NormalMode, emptyUserAnswers) mustBe changeRoutes.ChangeIndividualContactDetailsController.onPageLoad()
      }

      "must go from IndContactEmailPage to IndContactHavePhonePage" in {

        val userAnswers = emptyUserAnswers.set(IndContactEmailPage, "test@email").success.value
        navigator.nextPage(IndContactEmailPage, NormalMode, userAnswers) mustBe
          controllers.individual.routes.IndContactHavePhoneController.onPageLoad(NormalMode)
      }

      "must go from IndContactPhonePage to CheckYourAnswersPage" in {

        val userAnswers = emptyUserAnswers.set(IndContactPhonePage, "123456789").success.value
        navigator.nextPage(IndContactPhonePage, NormalMode, userAnswers) mustBe routes.CheckYourAnswersController.onPageLoad()
      }

      "must go from IsThisYourBusinessPage" - {

        "to IndContactEmailPage when Yes is selected for Sole reporter type" in {
          val updatedAnswers =
            emptyUserAnswers
              .set(ReporterTypePage, Sole).success.value
              .set(IsThisYourBusinessPage, true).success.value

          navigator
            .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
            .mustBe(controllers.individual.routes.IndContactEmailController.onPageLoad(NormalMode))
        }

        "to SoleTraderNotIdentifiedPage when No is selected for a Sole reporter type" in {
          val updatedAnswers =
            emptyUserAnswers
              .set(ReporterTypePage, Sole).success.value
              .set(IsThisYourBusinessPage, false).success.value

          navigator
            .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
            .mustBe(routes.SoleTraderNotIdentifiedController.onPageLoad)
        }

        "to DifferentBusinessPage when No is selected for an auto-matched Sole reporter type" in {
          val updatedAnswers =
            emptyUserAnswers
              .set(ReporterTypePage, Sole).success.value
              .set(IsThisYourBusinessPage, false).success.value
              .set(AutoMatchedUTRPage, utr).success.value

          navigator
            .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
            .mustBe(controllers.organisation.routes.DifferentBusinessController.onPageLoad())
        }

        val orgReporters = Table(
          "orgReporters",
          Seq(LimitedCompany, Partnership, LimitedPartnership, UnincorporatedAssociation): _*
        )

        forAll(orgReporters) {
          orgReporter =>
            s"to YourContactDetailsPage when Yes is selected for $orgReporter reporter type" in {
              ScalaCheckPropertyChecks.forAll(arbitrary[UserAnswers]) {
                answers =>
                  val updatedAnswers =
                    answers
                      .set(ReporterTypePage, orgReporter)
                      .success
                      .value
                      .set(IsThisYourBusinessPage, true)
                      .success
                      .value

                  navigator
                    .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
                    .mustBe(routes.YourContactDetailsController.onPageLoad(NormalMode))
              }
            }
        }

        forAll(orgReporters) {
          orgReporter =>
            s"to DifferentBusinessPage when No is selected for an auto-matched $orgReporter reporter type" in {
              ScalaCheckPropertyChecks.forAll(arbitrary[UserAnswers]) {
                answers =>
                  val updatedAnswers =
                    answers
                      .set(ReporterTypePage, orgReporter)
                      .success
                      .value
                      .set(IsThisYourBusinessPage, false)
                      .success
                      .value
                      .set(AutoMatchedUTRPage, utr)
                      .success
                      .value

                  navigator
                    .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
                    .mustBe(controllers.organisation.routes.DifferentBusinessController.onPageLoad())
              }
            }
        }

        "to YourContactDetailsPage when there is no ReporterType and Yes is selected" in {
          ScalaCheckPropertyChecks.forAll(arbitrary[UserAnswers]) {
            answers =>
              val updatedAnswers =
                answers
                  .remove(ReporterTypePage)
                  .success
                  .value
                  .set(IsThisYourBusinessPage, true)
                  .success
                  .value

              navigator
                .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
                .mustBe(routes.YourContactDetailsController.onPageLoad(NormalMode))
          }
        }

        "to BusinessNotIdentifiedPage when No is selected" in {
          ScalaCheckPropertyChecks.forAll(arbitrary[UserAnswers]) {
            answers =>
              val updatedAnswers =
                answers
                  .set(ReporterTypePage, LimitedCompany)
                  .success
                  .value
                  .set(IsThisYourBusinessPage, false)
                  .success
                  .value

              navigator
                .nextPage(IsThisYourBusinessPage, NormalMode, updatedAnswers)
                .mustBe(controllers.organisation.routes.BusinessNotIdentifiedController.onPageLoad())
          }
        }
      }

      "must go from IndDoYouHaveNINumberPage to IndWhatIsYourNamePage when user answers No" in {
        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, false)
          .success
          .value

        navigator
          .nextPage(IndDoYouHaveNINumberPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndWhatIsYourNameController.onPageLoad(NormalMode))
      }

      "must go from IndDoYouHaveNINumberPage to IndWhatIsYourNINumberPage when user answers Yes" in {
        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, true)
          .success
          .value

        navigator
          .nextPage(IndDoYouHaveNINumberPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndWhatIsYourNINumberController.onPageLoad(NormalMode))
      }

      "must go from IndWhatIsYourNamePage to IndDateOfBirthWithoutIdPage" in {
        navigator
          .nextPage(IndWhatIsYourNamePage, NormalMode, emptyUserAnswers)
          .mustBe(controllers.individual.routes.IndDateOfBirthWithoutIdController.onPageLoad(NormalMode))
      }

      "must go from DateOfBirthWithoutIdPage to IndWhereDoYouLivePage for user without Id" in {
        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, false)
          .success
          .value
          .set(DateOfBirthWithoutIdPage, LocalDate.now(Clock.systemUTC()))
          .success
          .value

        navigator
          .nextPage(DateOfBirthWithoutIdPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndWhereDoYouLiveController.onPageLoad(NormalMode))
      }

      "must go from DateOfBirthWithoutIdPage to IndIdentityConfirmedPage for user with Id" in {
        val userAnswers = emptyUserAnswers
          .set(IndDoYouHaveNINumberPage, true)
          .success
          .value
          .set(DateOfBirthWithoutIdPage, LocalDate.now(Clock.systemUTC()))
          .success
          .value

        navigator
          .nextPage(DateOfBirthWithoutIdPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndIdentityConfirmedController.onPageLoad(NormalMode))
      }

      "must go from DateOfBirthWithoutIdPage to JourneyRecoveryPage when NI Number answer not found" in {
        val userAnswers = emptyUserAnswers
          .set(DateOfBirthWithoutIdPage, LocalDate.now(Clock.systemUTC()))
          .success
          .value

        navigator
          .nextPage(DateOfBirthWithoutIdPage, NormalMode, userAnswers)
          .mustBe(routes.JourneyRecoveryController.onPageLoad())
      }

      "must go from IndWhereDoYouLivePage to IndWhatIsYourPostcodePage when user answers Yes" in {
        val userAnswers = emptyUserAnswers
          .set(IndWhereDoYouLivePage, true)
          .success
          .value

        navigator
          .nextPage(IndWhereDoYouLivePage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndWhatIsYourPostcodeController.onPageLoad(NormalMode))
      }

      "must go from IndWhereDoYouLivePage to IndNonUKAddressWithoutIdPage when user answers No" in {
        val userAnswers = emptyUserAnswers
          .set(IndWhereDoYouLivePage, false)
          .success
          .value

        navigator
          .nextPage(IndWhereDoYouLivePage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndNonUKAddressWithoutIdController.onPageLoad(NormalMode))
      }

      "must go from IndNonUKAddressWithoutIdPage to IndContactEmailPage" in {
        navigator
          .nextPage(IndNonUKAddressWithoutIdPage, NormalMode, emptyUserAnswers)
          .mustBe(controllers.individual.routes.IndContactEmailController.onPageLoad(NormalMode))
      }

      "must go to address selection when no addresses were returned" in {
        val answers = emptyUserAnswers.withPage(AddressLookupPage, Seq.empty[AddressLookup])
        navigator.nextPage(IndWhatIsYourPostcodePage, NormalMode, answers) mustBe IndSelectAddressController.onPageLoad(NormalMode)
      }

      "must go to address selection when no lookup result is stored" in {
        navigator.nextPage(IndWhatIsYourPostcodePage, NormalMode, emptyUserAnswers) mustBe IndSelectAddressController.onPageLoad(NormalMode)
      }

      "must go from IndWhatIsYourPostcodePage to IndIsThisYourAddressPage when there is only one matching address" in {
        ScalaCheckPropertyChecks.forAll(arbitrary[models.AddressLookup]) {
          addressLookup =>
            val userAnswers = emptyUserAnswers
              .set(AddressLookupPage, Seq(addressLookup))
              .success
              .value

            navigator
              .nextPage(IndWhatIsYourPostcodePage, NormalMode, userAnswers)
              .mustBe(controllers.individual.routes.IndIsThisYourAddressController.onPageLoad(NormalMode))
        }
      }

      "must go from IndWhatIsYourPostcodePage to IndSelectAddressPage when there is more than one matching address" in {
        ScalaCheckPropertyChecks.forAll(arbitrary[models.AddressLookup]) {
          addressLookup =>
            val userAnswers = emptyUserAnswers
              .set(AddressLookupPage, Seq(addressLookup, addressLookup))
              .success
              .value

            navigator
              .nextPage(IndWhatIsYourPostcodePage, NormalMode, userAnswers)
              .mustBe(controllers.individual.routes.IndSelectAddressController.onPageLoad(NormalMode))
        }
      }

      "must go from IsThisYourAddressPage to IndContactEmailPage when user answers Yes" in {
        val userAnswers = emptyUserAnswers
          .set(IsThisYourAddressPage, true)
          .success
          .value

        navigator
          .nextPage(IsThisYourAddressPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndContactEmailController.onPageLoad(NormalMode))
      }

      "must go from IsThisYourAddressPage to IndUKAddressWithoutIdPage when user answers No" in {
        val userAnswers = emptyUserAnswers
          .set(IsThisYourAddressPage, false)
          .success
          .value

        navigator
          .nextPage(IsThisYourAddressPage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndUKAddressWithoutIdController.onPageLoad(NormalMode))
      }

      "must go from IndSelectAddressPage to IndContactEmailPage" in {
        navigator
          .nextPage(IndSelectAddressPage, NormalMode, emptyUserAnswers)
          .mustBe(controllers.individual.routes.IndContactEmailController.onPageLoad(NormalMode))
      }

      "must go from IndContactHavePhonePage to IndContactPhonePage when user answers Yes" in {
        val userAnswers = emptyUserAnswers
          .set(IndContactHavePhonePage, true)
          .success
          .value

        navigator
          .nextPage(IndContactHavePhonePage, NormalMode, userAnswers)
          .mustBe(controllers.individual.routes.IndContactPhoneController.onPageLoad(NormalMode))
      }

      "must go from IndContactHavePhonePage to CheckYourAnswersPage when user answers No" in {
        val userAnswers = emptyUserAnswers.withPage(IndContactHavePhonePage, false)

        navigator
          .nextPage(IndContactHavePhonePage, NormalMode, userAnswers)
          .mustBe(routes.CheckYourAnswersController.onPageLoad())
      }

      "ReviewContactDetailsPage" - {
        "must navigate to ProvideHaveSecondContactController when answer is true" in {
          val userAnswers = emptyUserAnswers.withPage(
            ReviewContactDetailsPage,
            ReviewContactDetailsPageWrapper(true, None)
          )

          navigator
            .nextPage(ReviewContactDetailsPage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideHaveSecondContactController.onPageLoad(NormalMode))
        }

        "must navigate to PageUnavailableController when answer is false" in {
          val userAnswers = emptyUserAnswers.withPage(
            ReviewContactDetailsPage,
            ReviewContactDetailsPageWrapper(false, None)
          )

          navigator
            .nextPage(ReviewContactDetailsPage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.PrimaryContactNameController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(ReviewContactDetailsPage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "PrimaryContactNamePage" - {
        "must navigate to PrimaryContactEmailController when answer is present" in {
          val userAnswers = emptyUserAnswers.withPage(
            PrimaryContactNamePage,
            "orgName"
          )

          navigator
            .nextPage(PrimaryContactNamePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.PrimaryContactEmailController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(PrimaryContactNamePage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "PrimaryContactEmailPage" - {
        "must navigate to PrimaryContactHavePhoneController when answer is present" in {
          val userAnswers = emptyUserAnswers.withPage(
            PrimaryContactEmailPage,
            "orgName"
          )

          navigator
            .nextPage(PrimaryContactEmailPage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.PrimaryContactHavePhoneController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(PrimaryContactEmailPage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "PrimaryContactHavePhonePage" - {
        "must navigate to PrimaryContactHavePhoneController when answer is true" in {
          val userAnswers = emptyUserAnswers.withPage(
            PrimaryContactHavePhonePage,
            true
          )

          navigator
            .nextPage(PrimaryContactHavePhonePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.PrimaryContactPhoneController.onPageLoad(NormalMode))
        }

        "must navigate to ProvideHaveSecondContactController when answer is false" in {
          val userAnswers = emptyUserAnswers.withPage(
            PrimaryContactHavePhonePage,
            false
          )

          navigator
            .nextPage(PrimaryContactHavePhonePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideHaveSecondContactController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(PrimaryContactHavePhonePage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "PrimaryContactPhonePage" - {
        "must navigate to ProvideHaveSecondContactController when answer is present" in {
          val userAnswers = emptyUserAnswers.withPage(
            PrimaryContactPhonePage,
            "07532555010"
          )

          navigator
            .nextPage(PrimaryContactPhonePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideHaveSecondContactController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(PrimaryContactEmailPage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "ProvideHaveSecondContactPage" - {
        "must navigate to ProvideSecondContactNameController when answer is true" in {
          val userAnswers = emptyUserAnswers.withPage(
            ProvideHaveSecondContactPage,
            true
          )

          navigator
            .nextPage(ProvideHaveSecondContactPage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideSecondContactNameController.onPageLoad(NormalMode))
        }

        "must navigate to PageUnavailableController when answer is false" in {
          val userAnswers = emptyUserAnswers.withPage(
            ProvideHaveSecondContactPage,
            false
          )

          navigator
            .nextPage(ProvideHaveSecondContactPage, NormalMode, userAnswers)
            .mustBe(controllers.routes.PageUnavailableController.onPageLoad())
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(ProvideHaveSecondContactPage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "ProvideSecondContactNamePage" - {
        "must navigate to ProvideSecondContactEmailController when answer is present" in {
          val userAnswers = emptyUserAnswers.withPage(
            ProvideSecondContactNamePage,
            "orgName"
          )

          navigator
            .nextPage(ProvideSecondContactNamePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideSecondContactEmailController.onPageLoad(NormalMode))
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(ProvideSecondContactNamePage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "ProvideSecondContactHavePhonePage" - {
        "must navigate to ProvideSecondContactPhoneController when answer is true" in {
          val userAnswers = emptyUserAnswers.withPage(
            ProvideSecondContactHavePhonePage,
            true
          )

          navigator
            .nextPage(ProvideSecondContactHavePhonePage, NormalMode, userAnswers)
            .mustBe(controllers.provideContactDetails.routes.ProvideSecondContactPhoneController.onPageLoad(NormalMode))
        }

        "must navigate to PageUnavailableController when answer is false" in { // TODO DAC6-4615 /provide-contact/check-answers
          val userAnswers = emptyUserAnswers.withPage(
            ProvideSecondContactHavePhonePage,
            false
          )

          navigator
            .nextPage(ProvideSecondContactHavePhonePage, NormalMode, userAnswers)
            .mustBe(controllers.routes.PageUnavailableController.onPageLoad())
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(ProvideHaveSecondContactPage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }

      "ProvideSecondContactPhonePage" - {
        "must navigate to ProvideSecondContactEmailController when answer is present" in { // TODO DAC6-4615 /provide-contact/check-answers
          val userAnswers = emptyUserAnswers.withPage(
            ProvideSecondContactPhonePage,
            "07534222030"
          )

          navigator
            .nextPage(ProvideSecondContactPhonePage, NormalMode, userAnswers)
            .mustBe(controllers.routes.PageUnavailableController.onPageLoad())
        }

        "must navigate to JourneyRecoveryController when answer/page is missing" in {
          navigator
            .nextPage(ProvideSecondContactPhonePage, NormalMode, emptyUserAnswers)
            .mustBe(routes.JourneyRecoveryController.onPageLoad())
        }
      }
    }
  }

}

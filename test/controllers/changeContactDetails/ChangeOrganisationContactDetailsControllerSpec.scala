/*
 * Copyright 2024 HM Revenue & Customs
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

package controllers.changeContactDetails

import base.SpecBase
import controllers.actions.{FakeSubscriptionIdRetrievalAction, SubscriptionIdRetrievalAction}
import controllers.changeContactDetails.routes.ChangeOrganisationContactDetailsController
import controllers.{routes, ContactDetailsMissingController}
import generators.{ModelGenerators, UserAnswersGenerator}
import helpers.JsonFixtures.subscriptionId
import models.audit.AuditResult.AuditSent
import models.audit.UpdateContactDetailsAuditRequest
import models.subscription.request.UpdateSubscriptionRequest
import models.subscription.response.{DisplayResponseDetail, DisplaySubscriptionResponse, OrganisationRegistrationType}
import models.{CheckMode, SubscriptionID, UserAnswers}
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.{any, eq as mEq}
import org.mockito.Mockito.verify
import org.mockito.MockitoSugar.{reset, times, when}
import org.scalacheck.Arbitrary.arbitrary
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks
import pages.changeContactDetails.*
import play.api.http.Status.{INTERNAL_SERVER_ERROR, OK, SEE_OTHER}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.{AuditService, SubscriptionService, SuccessfulContactDetailsUpdate}
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import views.html.ThereIsAProblemView

import scala.concurrent.{ExecutionContext, Future}

class ChangeOrganisationContactDetailsControllerSpec extends SpecBase with MockitoSugar with ScalaCheckPropertyChecks with UserAnswersGenerator
    with ModelGenerators {

  private val mockSubscriptionService           = mock[SubscriptionService]
  private val mockAuditService                  = mock[AuditService]
  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  override def beforeEach(): Unit = {
    reset(mockSubscriptionService, mockAuditService)
    super.beforeEach()
  }

  "ChangeOrganisationContactDetails Controller" - {
    when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
      .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))

    "onPageLoad" - {
      "must return OK and show 'confirm and send' button for a GET request when there is no change to the contact details" in {
        forAll(arbitrary[DisplaySubscriptionResponse], orgChangeContact.arbitrary) {
          (subscription, userAnswers) =>
            val userAnswersOpt = Some(userAnswers)

            when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
              .thenReturn(Future.successful(Option(subscription)))
            when(mockSubscriptionService.populateUserAnswersFromOrgSubscription(any[UserAnswers](), any[DisplayResponseDetail]()))
              .thenReturn(userAnswersOpt)
            when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
              .thenReturn(Some(true))
            when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswersOpt))
            when(mockSessionRepository.set(userAnswers.withPage(ChangeContactDetailsInProgressPage, true)))
              .thenReturn(Future.successful(true))

            val application = applicationBuilder(userAnswersOpt)
              .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
              .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
              .build()

            running(application) {
              val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

              val result = route(application, request).value

              status(result) mustEqual OK
              val page = Jsoup.parse(contentAsString(result))
              page.getElementsContainingText("Confirm and send").isEmpty mustBe false

              page.getElementsContainingText("Back to manage your CRS and FATCA reports").toString
                .must(include(routes.IndexController.onPageLoad.url))
            }
        }
      }

      "must return InternalServerError when there is no change to the contact details and checkIfOrgContactDetailsHasChanged returns None" in {
        forAll(arbitrary[DisplaySubscriptionResponse], orgChangeContact.arbitrary) {
          (subscription, userAnswers) =>
            val userAnswersOpt = Some(userAnswers)

            when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
              .thenReturn(Future.successful(Option(subscription)))
            when(mockSubscriptionService.populateUserAnswersFromOrgSubscription(any[UserAnswers](), any[DisplayResponseDetail]()))
              .thenReturn(userAnswersOpt)
            when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
              .thenReturn(None)

            when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswersOpt))

            when(mockSessionRepository.set(userAnswers.withPage(ChangeContactDetailsInProgressPage, true)))
              .thenReturn(Future.successful(true))

            val application = applicationBuilder(userAnswersOpt)
              .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
              .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
              .build()

            running(application) {
              val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

              val result = route(application, request).value

              status(result) mustEqual INTERNAL_SERVER_ERROR

            }
        }
      }

      "must not populate userAnswers with subscription from backend when change contact details is in progress" in {
        forAll(arbitrary[DisplaySubscriptionResponse], orgChangeContact.arbitrary) {
          (subscription, userAnswers) =>
            val userAnswersOpt = Some(userAnswers.withPage(ChangeContactDetailsInProgressPage, true))

            when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
              .thenReturn(Future.successful(Option(subscription)))
            when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
              .thenReturn(Some(true))
            when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswersOpt))

            val application = applicationBuilder(userAnswersOpt)
              .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
              .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
              .build()

            running(application) {
              val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

              val result = route(application, request).value

              status(result) mustEqual OK
              val page = Jsoup.parse(contentAsString(result))
              page.getElementsContainingText("Confirm and send").isEmpty mustBe false
            }
        }
      }

      "must return OK but hide 'confirm and send' button for a GET request when there are changes to the contact details" in {
        forAll(arbitrary[DisplaySubscriptionResponse], orgChangeContact.arbitrary) {
          (subscription, userAnswers) =>
            val userAnswersOpt = Some(userAnswers)

            when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
              .thenReturn(Future.successful(Option(subscription)))

            when(mockSubscriptionService.populateUserAnswersFromOrgSubscription(any[UserAnswers](), any[DisplayResponseDetail]()))
              .thenReturn(userAnswersOpt)

            when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
              .thenReturn(Some(false))

            when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswersOpt))
            when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

            val application = applicationBuilder(userAnswersOpt)
              .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
              .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
              .build()

            running(application) {
              val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

              val result = route(application, request).value

              status(result) mustEqual OK
              val page = Jsoup.parse(contentAsString(result))
              page.getElementsContainingText("Confirm and send").isEmpty mustBe true
            }
        }
      }

      "must redirect to ContactDetailsMissingController with OrganisationHaveSecondContactController continueUrl when second contact details are missing" in {
        val incompleteSecondContactAnswers =
          emptyUserAnswers
            .withPage(ChangeContactDetailsInProgressPage, true)
            .withPage(OrganisationContactNamePage, "Test Name")
            .withPage(OrganisationContactEmailPage, "test@example.com")
            .withPage(OrganisationContactHavePhonePage, false)

        val subscription = arbitrary[DisplaySubscriptionResponse].sample.value

        when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Option(subscription)))

        when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
          .thenReturn(Some(true))

        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(incompleteSecondContactAnswers)))

        val application = applicationBuilder(Some(incompleteSecondContactAnswers))
          .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
          .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
          .build()

        running(application) {
          val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.ContactDetailsMissingController.onPageLoad().url

          flash(result).get(ContactDetailsMissingController.continueUrlKey).value mustEqual
            controllers.changeContactDetails.routes.OrganisationHaveSecondContactController.onPageLoad(CheckMode).url
        }
      }

      "must redirect to ContactDetailsMissingController with OrganisationContactNameController continueUrl when primary contact details are missing" in {
        val subscription   = arbitrary[DisplaySubscriptionResponse].sample.value
        val userAnswersOpt = Some(emptyUserAnswers.withPage(ChangeContactDetailsInProgressPage, true))

        when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Option(subscription)))
        when(mockSubscriptionService.checkIfOrgContactDetailsHasChanged(any[DisplaySubscriptionResponse](), any[UserAnswers]()))
          .thenReturn(Some(true))
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswersOpt))

        val application = applicationBuilder(userAnswersOpt)
          .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
          .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
          .build()

        running(application) {
          val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual routes.ContactDetailsMissingController.onPageLoad().url
          flash(result).get(ContactDetailsMissingController.continueUrlKey).value mustEqual
            controllers.changeContactDetails.routes.OrganisationContactNameController.onPageLoad(CheckMode).url
        }
      }

      "must return 'Internal server error' page on failing to read subscription details" in {
        val userAnswers = Some(emptyUserAnswers)

        when(mockSubscriptionService.getSubscription(mEq(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(None))

        val application = applicationBuilder(userAnswers)
          .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
          .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
          .build()

        running(application) {
          val request = FakeRequest(GET, ChangeOrganisationContactDetailsController.onPageLoad().url)
          val view    = application.injector.instanceOf[ThereIsAProblemView]

          val result = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR
          contentAsString(result) mustEqual view()(request, messages(application)).toString
        }
      }
    }

    "onSubmit" - {
      "redirect to confirmation page on updating ContactDetails and clears useranswers" in {
        reset(mockSessionRepository)

        val userAnswers = Some(emptyUserAnswers
          .withPage(OrganisationContactPhonePage, validPhoneNumber(11).toString)
          .withPage(ChangeContactDetailsInProgressPage, true))

        val original = mock[DisplaySubscriptionResponse]
        val updated  = mock[UpdateSubscriptionRequest]
        val update   = SuccessfulContactDetailsUpdate(original, updated)

        val auditRequest = UpdateContactDetailsAuditRequest(
          fatcaId = subscriptionId.value,
          affinityType = AffinityGroup.Organisation.toString,
          firstContactName = Some("Test Contact"),
          firstContactEmail = Some("contact@test.com")
        )

        when(mockSubscriptionService.updateContactDetailsWithAuditData(
          mEq(subscriptionId),
          any[UserAnswers](),
          mEq(OrganisationRegistrationType)
        )(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(update)))

        when(mockAuditService.buildOrganisationUpdateContactDetails(
          original,
          updated,
          subscriptionId,
          AffinityGroup.Organisation
        )).thenReturn(Some(auditRequest))

        when(mockAuditService.sendUpdateContactDetails(mEq(auditRequest))(any[HeaderCarrier]()))
          .thenReturn(Future.successful(AuditSent))
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswers))
        when(mockSessionRepository.clear(any())).thenReturn(Future.successful(true))

        val application = applicationBuilder(userAnswers)
          .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
          .overrides(bind[AuditService].toInstance(mockAuditService))
          .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
          .build()

        running(application) {
          val request = FakeRequest(POST, ChangeOrganisationContactDetailsController.onSubmit().url)

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual controllers.routes.DetailsUpdatedController.onPageLoad().url
          verify(mockSessionRepository, times(1)).clear(any())
          verify(mockAuditService, times(1)).buildOrganisationUpdateContactDetails(
            original,
            updated,
            subscriptionId,
            AffinityGroup.Organisation
          )
          verify(mockAuditService, times(1)).sendUpdateContactDetails(mEq(auditRequest))(any[HeaderCarrier]())
        }
      }

      "return 'technical difficulties' page on failing to update ContactDetails" in {
        val userAnswers = Some(emptyUserAnswers)

        when(mockSubscriptionService.updateContactDetailsWithAuditData(
          any[SubscriptionID](),
          any[UserAnswers](),
          mEq(OrganisationRegistrationType)
        )(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(None))
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(userAnswers))

        val application = applicationBuilder(userAnswers)
          .overrides(bind[SubscriptionService].toInstance(mockSubscriptionService))
          .overrides(bind[AuditService].toInstance(mockAuditService))
          .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
          .build()

        running(application) {
          val request = FakeRequest(POST, ChangeOrganisationContactDetailsController.onSubmit().url)
          val view    = application.injector.instanceOf[ThereIsAProblemView]

          val result = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR
          contentAsString(result) mustEqual view()(request, messages(application)).toString
          verify(mockAuditService, times(0)).sendUpdateContactDetails(any[UpdateContactDetailsAuditRequest]())(any[HeaderCarrier]())
        }
      }
    }
  }

}

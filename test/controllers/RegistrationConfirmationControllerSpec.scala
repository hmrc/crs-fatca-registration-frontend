/*
 * Copyright 2026 HM Revenue & Customs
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

package controllers

import base.SpecBase
import generators.UserAnswersGenerator
import models.audit.AuditResult
import models.audit.AuditResult.AuditSent
import models.{SubscriptionID, UserAnswers}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.MockitoSugar.{atLeastOnce, never, reset, verify, when}
import org.scalatest.BeforeAndAfterEach
import org.scalatestplus.scalacheck.ScalaCheckPropertyChecks.forAll
import pages.changeContactDetails.OrganisationSecondContactEmailPage
import pages.{ContactEmailPage, IndContactEmailPage, SecondContactEmailPage, SubscriptionIDPage}
import play.api.Application
import play.api.inject.bind
import play.api.libs.json.Json
import play.api.test.FakeRequest
import play.api.test.Helpers._
import services.AuditService
import uk.gov.hmrc.auth.core.AffinityGroup
import views.html.{PageUnavailableView, RegistrationConfirmationView}

import scala.concurrent.{Future, Promise}

class RegistrationConfirmationControllerSpec
    extends SpecBase
    with UserAnswersGenerator
    with BeforeAndAfterEach {

  private val mockAuditService: AuditService = mock[AuditService]

  private val firstContactEmail  = "first@user.com"
  private val secondContactEmail = "second@user.com"

  private val registrationConfirmationRoute =
    routes.RegistrationConfirmationController.onPageLoad().url

  override def beforeEach(): Unit = {
    reset(mockAuditService)

    when(
      mockAuditService.sendCreateRegistration(any(), any(), any())(any())
    ).thenReturn(Future.successful(AuditSent))

    super.beforeEach()
  }

  private def buildApplication(userAnswers: UserAnswers, affinityGroup: AffinityGroup): Application =
    applicationBuilder(
      userAnswers = Some(userAnswers),
      affinityGroup
    )
      .overrides(
        bind[AuditService].toInstance(mockAuditService)
      )
      .build()

  private def mockClearSession(userAnswers: UserAnswers, successful: Boolean = true): Unit =
    when(
      mockSessionRepository.set(eqTo(userAnswers.copy(data = Json.obj())))
    ).thenReturn(Future.successful(successful))

  "RegistrationConfirmation Controller" - {

    "must return OK and the correct view for an organisation with one contact" in {

      forAll(orgWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(SubscriptionIDPage, subscriptionId)
            .withPage(ContactEmailPage, firstContactEmail)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[RegistrationConfirmationView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(subscriptionId.value, firstContactEmail, None)(request, messages(application)).toString
          }
      }

      verify(mockAuditService, atLeastOnce).sendCreateRegistration(
        any[UserAnswers],
        any[SubscriptionID],
        eqTo(AffinityGroup.Organisation)
      )(any())
    }

    "must return OK and the correct view for an organisation with two contacts" in {

      forAll(orgWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(SubscriptionIDPage, subscriptionId)
            .withPage(ContactEmailPage, firstContactEmail)
            .withPage(SecondContactEmailPage, secondContactEmail)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[RegistrationConfirmationView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(subscriptionId.value, firstContactEmail, Some(secondContactEmail))(
                request,
                messages(application)
              ).toString
          }
      }

      verify(mockAuditService, atLeastOnce).sendCreateRegistration(
        any[UserAnswers],
        any[SubscriptionID],
        eqTo(AffinityGroup.Organisation)
      )(any())
    }

    "must return OK and the correct view when the second email is held on OrganisationSecondContactEmailPage" in {

      forAll(orgWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(SubscriptionIDPage, subscriptionId)
            .withPage(ContactEmailPage, firstContactEmail)
            .withPage(OrganisationSecondContactEmailPage, secondContactEmail)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[RegistrationConfirmationView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(subscriptionId.value, firstContactEmail, Some(secondContactEmail))(
                request,
                messages(application)
              ).toString
          }
      }

      verify(mockAuditService, atLeastOnce).sendCreateRegistration(
        any[UserAnswers],
        any[SubscriptionID],
        eqTo(AffinityGroup.Organisation)
      )(any())
    }

    "must return OK and the correct view for an individual with one contact" in {

      forAll(indWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(SubscriptionIDPage, subscriptionId)
            .withPage(IndContactEmailPage, firstContactEmail)

          val application = buildApplication(answers, AffinityGroup.Individual)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[RegistrationConfirmationView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(subscriptionId.value, firstContactEmail, None)(request, messages(application)).toString
          }
      }

      verify(mockAuditService, atLeastOnce).sendCreateRegistration(
        any[UserAnswers],
        any[SubscriptionID],
        eqTo(AffinityGroup.Individual)
      )(any())
    }

    "must return OK and the PageUnavailable view when unable to empty user answers data" in {

      forAll(orgWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .withPage(SubscriptionIDPage, subscriptionId)
            .withPage(ContactEmailPage, firstContactEmail)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers, successful = false)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[PageUnavailableView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(routes.IndexController.onPageLoad.url)(request, messages(application)).toString
          }
      }

      verify(mockAuditService, never).sendCreateRegistration(any(), any(), any())(any())
    }

    "must return OK and the PageUnavailable view when the subscription ID is missing" in {

      forAll(orgWithId.arbitrary) {
        (userAnswers: UserAnswers) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(ContactEmailPage, firstContactEmail)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[PageUnavailableView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(routes.IndexController.onPageLoad.url)(request, messages(application)).toString
          }
      }

      verify(mockAuditService, never).sendCreateRegistration(any(), any(), any())(any())
    }

    "must return OK and the PageUnavailable view when the first contact email is missing" in {

      forAll(orgWithId.arbitrary, arbitrarySubscriptionID.arbitrary) {
        (userAnswers: UserAnswers, subscriptionId: SubscriptionID) =>

          val answers = userAnswers
            .copy(data = Json.obj())
            .withPage(SubscriptionIDPage, subscriptionId)

          val application = buildApplication(answers, AffinityGroup.Organisation)

          mockClearSession(answers)

          running(application) {
            val request = FakeRequest(GET, registrationConfirmationRoute)
            val result  = route(application, request).value
            val view    = application.injector.instanceOf[PageUnavailableView]

            status(result) mustEqual OK

            contentAsString(result) mustEqual
              view(routes.IndexController.onPageLoad.url)(request, messages(application)).toString
          }
      }

      verify(mockAuditService, never).sendCreateRegistration(any(), any(), any())(any())
    }

    "must not wait for the audit event to complete before returning the confirmation page" in {

      val subscriptionId = SubscriptionID("FATCA123456")

      val userAnswers = orgWithId.arbitrary.sample.value
        .copy(data = Json.obj())
        .withPage(SubscriptionIDPage, subscriptionId)
        .withPage(ContactEmailPage, firstContactEmail)

      val auditPromise = Promise[AuditResult]()

      when(
        mockAuditService.sendCreateRegistration(any(), any(), any())(any())
      ).thenReturn(auditPromise.future)

      val application = buildApplication(userAnswers, AffinityGroup.Organisation)

      mockClearSession(userAnswers)

      running(application) {
        val request = FakeRequest(GET, registrationConfirmationRoute)
        val result  = route(application, request).value
        val view    = application.injector.instanceOf[RegistrationConfirmationView]

        status(result) mustEqual OK

        contentAsString(result) mustEqual
          view(subscriptionId.value, firstContactEmail, None)(request, messages(application)).toString

        verify(mockAuditService).sendCreateRegistration(
          eqTo(userAnswers),
          eqTo(subscriptionId),
          eqTo(AffinityGroup.Organisation)
        )(any())

        auditPromise.isCompleted mustBe false
      }
    }
  }

}

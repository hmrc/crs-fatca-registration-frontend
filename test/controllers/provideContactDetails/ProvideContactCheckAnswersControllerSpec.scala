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

package controllers.provideContactDetails

import base.SpecBase
import controllers.actions.{FakeSubscriptionIdRetrievalAction, SubscriptionIdRetrievalAction}
import helpers.JsonFixtures.subscriptionId
import models.subscription.response.OrganisationRegistrationType
import org.mockito.ArgumentMatchers.any
import org.mockito.MockitoSugar.{reset, when}
import pages.provideContactDetails.{PrimaryContactEmailPage, PrimaryContactHavePhonePage, PrimaryContactNamePage, ProvideHaveSecondContactPage}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.SubscriptionService
import uk.gov.hmrc.auth.core.AffinityGroup
import viewmodels.govuk.all.{FluentSummaryList, SummaryListViewModel}
import viewmodels.provideContactDetails.CheckAnswersViewModel
import views.html.ProvideContactCheckAnswersView

import scala.concurrent.Future

class ProvideContactCheckAnswersControllerSpec extends SpecBase {

  val mockService = mock[SubscriptionService]

  override def beforeEach(): Unit = {
    reset(mockSessionRepository, mockService)
    super.beforeEach()
  }

  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
    .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))

  "ProvideContactCheckAnswers Controller" - {

    "must return OK and the correct view for a GET" in {

      val ua = emptyUserAnswers.withPage(PrimaryContactNamePage, "testname")
        .withPage(PrimaryContactEmailPage, "test@test.com")
        .withPage(PrimaryContactHavePhonePage, false)
        .withPage(ProvideHaveSecondContactPage, false)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(ua)))

      val application = applicationBuilder(userAnswers = Some(ua)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()
      val firstContactSummary = SummaryListViewModel(CheckAnswersViewModel.firstContactRows(ua)(messages(application))).withCssClass("govuk-!-margin-bottom-0")
      val secondContactSummary =
        SummaryListViewModel(CheckAnswersViewModel.secondContactRows(ua)(messages(application))).withCssClass("govuk-!-margin-bottom-0")

      running(application) {
        val request = FakeRequest(GET, controllers.provideContactDetails.routes.ProvideContactCheckAnswersController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[ProvideContactCheckAnswersView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(firstContactSummary, secondContactSummary)(request, messages(application)).toString
      }
    }

    "must redirect to ThereIsAProblem Page when missing answer" in {

      val ua = emptyUserAnswers.withPage(PrimaryContactNamePage, "testname")
        .withPage(PrimaryContactEmailPage, "test@test.com")
        .withPage(PrimaryContactHavePhonePage, false)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(ua)))

      val application = applicationBuilder(userAnswers = Some(ua)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, controllers.provideContactDetails.routes.ProvideContactCheckAnswersController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[ProvideContactCheckAnswersView]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.ThereIsAProblemController.onPageLoad().url
      }
    }

    "must redirect ContactUpdated when service returns success" in {

      val ua = emptyUserAnswers.withPage(PrimaryContactNamePage, "testname")
        .withPage(PrimaryContactEmailPage, "test@test.com")
        .withPage(PrimaryContactHavePhonePage, false)
        .withPage(ProvideHaveSecondContactPage, false)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(ua)))
      when(mockService.updateMigratedContactDetails(any(), any())(any(), any())).thenReturn(Future.successful(()))
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

      val application = applicationBuilder(userAnswers = Some(ua)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction),
        bind[SubscriptionService].toInstance(mockService)
      ).build()

      running(application) {
        val request = FakeRequest(POST, controllers.provideContactDetails.routes.ProvideContactCheckAnswersController.onSubmit().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.provideContactDetails.routes.DetailsUpdatedController.onPageLoad().url
      }

    }

    "must redirect ThereIsAProblem page when primary email not present" in {

      val ua = emptyUserAnswers.withPage(PrimaryContactNamePage, "testname")

      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(ua)))

      val application = applicationBuilder(userAnswers = Some(ua)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(POST, controllers.provideContactDetails.routes.ProvideContactCheckAnswersController.onSubmit().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.ThereIsAProblemController.onPageLoad().url
      }

    }

  }

}

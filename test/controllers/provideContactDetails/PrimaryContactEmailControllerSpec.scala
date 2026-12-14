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
import forms.ContactEmailFormProvider
import helpers.JsonFixtures.subscriptionId
import models.NormalMode
import models.subscription.response.OrganisationRegistrationType
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.verify
import org.mockito.MockitoSugar.{reset, times, when}
import pages.ContactEmailPage
import pages.provideContactDetails.{PrimaryContactEmailPage, PrimaryContactNamePage}
import play.api.http.Status.{BAD_REQUEST, OK, SEE_OTHER}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.AffinityGroup
import views.html.provideContactDetails.PrimaryContactEmailView

import scala.concurrent.Future

class PrimaryContactEmailControllerSpec extends SpecBase {

  private val formProvider = new ContactEmailFormProvider()
  private val form         = formProvider()

  private val contactName = "Test Contact Name"
  private val validEmail  = "test@example.com"

  private lazy val primaryContactEmailRoute =
    controllers.provideContactDetails.routes.PrimaryContactEmailController.onPageLoad(NormalMode).url

  override def beforeEach(): Unit = {
    reset(mockSessionRepository)
    super.beforeEach()
  }

  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
    .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))

  "PrimaryContactEmail Controller" - {

    "must return OK and the correct view for a GET with contact name from userAnswers" in {
      val userAnswers = emptyUserAnswers.withPage(PrimaryContactNamePage, contactName)

      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, primaryContactEmailRoute)
        val view    = application.injector.instanceOf[PrimaryContactEmailView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, contactName)(request, messages(application)).toString
      }
    }

    "must return OK and fall back to default contact name when PrimaryContactNamePage is not present" in {
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request     = FakeRequest(GET, primaryContactEmailRoute)
        val view        = application.injector.instanceOf[PrimaryContactEmailView]
        val defaultName = "your first contact"

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, defaultName)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {
      val userAnswers = emptyUserAnswers
        .withPage(PrimaryContactNamePage, contactName)
        .withPage(PrimaryContactEmailPage, validEmail)

      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, primaryContactEmailRoute)
        val view    = application.injector.instanceOf[PrimaryContactEmailView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(validEmail), NormalMode, contactName)(request, messages(application)).toString
      }
    }

    "must redirect to the next page when valid data is submitted" in {
      val userAnswers = emptyUserAnswers.withPage(PrimaryContactNamePage, contactName)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(
          bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
          bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
        ).build()

      running(application) {
        val request = FakeRequest(POST, primaryContactEmailRoute)
          .withFormUrlEncodedBody(("value", validEmail))

        val expectedUserAnswers = userAnswers.withPage(PrimaryContactEmailPage, validEmail)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
        verify(mockSessionRepository, times(1)).set(eqTo(expectedUserAnswers))
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {
      val userAnswers = emptyUserAnswers.withPage(PrimaryContactNamePage, contactName)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request   = FakeRequest(POST, primaryContactEmailRoute).withFormUrlEncodedBody(("value", ""))
        val boundForm = form.bind(Map("value" -> ""))
        val view      = application.injector.instanceOf[PrimaryContactEmailView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode, contactName)(request, messages(application)).toString
        verify(mockSessionRepository, times(0)).set(any())
      }
    }
  }

}

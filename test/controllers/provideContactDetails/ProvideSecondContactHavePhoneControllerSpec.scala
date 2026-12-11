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
import forms.ContactHavePhoneFormProvider
import generators.ModelGenerators
import helpers.JsonFixtures.subscriptionId
import models.NormalMode
import models.subscription.response.OrganisationRegistrationType
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.verify
import org.mockito.MockitoSugar.{reset, times, when}
import pages.provideContactDetails.{ProvideSecondContactHavePhonePage, ProvideSecondContactNamePage}
import play.api.http.Status.{BAD_REQUEST, OK, SEE_OTHER}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.AffinityGroup
import views.html.provideContactDetails.ProvideSecondContactHavePhoneView

import scala.concurrent.Future

class ProvideSecondContactHavePhoneControllerSpec extends SpecBase with ModelGenerators {

  private val formProvider = new ContactHavePhoneFormProvider()
  private val form         = formProvider("provideContactHavePhone.required.key")

  private val secondContactName = "testSecondName"

  private lazy val provideSecondContactHavePhoneRoute =
    controllers.provideContactDetails.routes.ProvideSecondContactHavePhoneController.onPageLoad(NormalMode).url

  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  override def beforeEach(): Unit = {
    reset(mockSessionRepository, mockSubscriptionIdRetrievalAction)
    when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
      .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))
    super.beforeEach()
  }

  "ProvideSecondContactHavePhone Controller" - {

    "must return OK and the correct view for a GET with second contact name from userAnswers" in {
      val userAnswers = emptyUserAnswers.withPage(ProvideSecondContactNamePage, secondContactName)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, provideSecondContactHavePhoneRoute)
        val view    = application.injector.instanceOf[ProvideSecondContactHavePhoneView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, secondContactName, NormalMode)(request, messages(application)).toString
      }
    }

    "must return OK and fall back to default second contact name when ProvideSecondContactNamePage is missing" in {
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request     = FakeRequest(GET, provideSecondContactHavePhoneRoute)
        val view        = application.injector.instanceOf[ProvideSecondContactHavePhoneView]
        val defaultName = messages(application)("default.secondContact.name")

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, defaultName, NormalMode)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {
      val userAnswers = emptyUserAnswers
        .withPage(ProvideSecondContactNamePage, secondContactName)
        .withPage(ProvideSecondContactHavePhonePage, true)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, provideSecondContactHavePhoneRoute)
        val view    = application.injector.instanceOf[ProvideSecondContactHavePhoneView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(true), secondContactName, NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to the next page when valid data is submitted" in {
      val userAnswers = emptyUserAnswers.withPage(ProvideSecondContactNamePage, secondContactName)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))
      when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .overrides(
          bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
          bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
        ).build()

      running(application) {
        val request = FakeRequest(POST, provideSecondContactHavePhoneRoute)
          .withFormUrlEncodedBody(("value", "true"))

        val expectedUserAnswers = userAnswers.withPage(ProvideSecondContactHavePhonePage, true)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
        verify(mockSessionRepository, times(1)).set(eqTo(expectedUserAnswers))
      }
    }

    "must return a Bad Request and errors when invalid data is submitted with second contact name" in {
      val userAnswers = emptyUserAnswers.withPage(ProvideSecondContactNamePage, secondContactName)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

      val application = applicationBuilder(userAnswers = Some(userAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request   = FakeRequest(POST, provideSecondContactHavePhoneRoute).withFormUrlEncodedBody(("value", ""))
        val boundForm = form.bind(Map("value" -> ""))
        val view      = application.injector.instanceOf[ProvideSecondContactHavePhoneView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, secondContactName, NormalMode)(request, messages(application)).toString
        verify(mockSessionRepository, times(0)).set(any())
      }
    }

    "must return a Bad Request and errors with default second contact name when invalid data is submitted and ProvideSecondContactNamePage is missing" in {
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request     = FakeRequest(POST, provideSecondContactHavePhoneRoute).withFormUrlEncodedBody(("value", ""))
        val boundForm   = form.bind(Map("value" -> ""))
        val view        = application.injector.instanceOf[ProvideSecondContactHavePhoneView]
        val defaultName = messages(application)("default.secondContact.name")

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, defaultName, NormalMode)(request, messages(application)).toString
        verify(mockSessionRepository, times(0)).set(any())
      }
    }
  }

}

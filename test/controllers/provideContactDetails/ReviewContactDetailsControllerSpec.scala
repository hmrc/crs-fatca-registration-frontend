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
import forms.provideContactDetails.ProvideContactDetailsYesNoProvider
import generators.ModelGenerators
import helpers.JsonFixtures.subscriptionId
import models.subscription.request.fullName
import models.subscription.response.{DisplaySubscriptionResponse, OrganisationRegistrationType}
import models.{NormalMode, ReviewContactDetailsPageWrapper}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.verify
import org.mockito.MockitoSugar.{reset, times, when}
import org.scalacheck.Arbitrary.arbitrary
import org.scalatestplus.mockito.MockitoSugar
import pages.provideContactDetails.{
  PrimaryContactEmailPage,
  PrimaryContactHavePhonePage,
  PrimaryContactNamePage,
  PrimaryContactPhonePage,
  ReviewContactDetailsPage
}
import play.api.http.Status.{BAD_REQUEST, INTERNAL_SERVER_ERROR, OK, SEE_OTHER}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.SubscriptionService
import uk.gov.hmrc.auth.core.AffinityGroup
import uk.gov.hmrc.http.HeaderCarrier
import views.html.ThereIsAProblemView
import views.html.provideContactDetails.ReviewContactDetailsView

import scala.concurrent.{ExecutionContext, Future}

class ReviewContactDetailsControllerSpec extends SpecBase with MockitoSugar with ModelGenerators {

  val formProvider = new ProvideContactDetailsYesNoProvider()
  private val form = formProvider("reviewContactDetails.error.required")

  private val mockSubscriptionService           = mock[SubscriptionService]
  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  private lazy val reviewContactDetailsRoute =
    controllers.provideContactDetails.routes.ReviewContactDetailsController.onPageLoad(NormalMode).url

  private val subscriptionResponse = arbitrary[DisplaySubscriptionResponse].sample.value
  private val contactInformation   = subscriptionResponse.success.crfaSubscriptionDetails.primaryContact

  override def beforeEach(): Unit = {
    reset(mockSubscriptionService, mockSessionRepository)
    when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
      .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))
    super.beforeEach()
  }

  "ReviewContactDetails Controller" - {
    "onPageLoad" - {
      "must return OK and the correct view for a GET when there is no existing answer" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(subscriptionResponse)))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, reviewContactDetailsRoute)
          val view    = application.injector.instanceOf[ReviewContactDetailsView]

          val result = route(application, request).value

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(form, contactInformation, NormalMode)(request, messages(application)).toString
        }
      }

      "must populate the view correctly on a GET when the question has previously been answered" in {

        val wrapper = ReviewContactDetailsPageWrapper(
          pageAnswer = true,
          primaryContactDetailsCache = Some(contactInformation)
        )
        val userAnswers = emptyUserAnswers.withPage(ReviewContactDetailsPage, wrapper)

        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(subscriptionResponse)))

        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(userAnswers)))

        val application = applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, reviewContactDetailsRoute)
          val view    = application.injector.instanceOf[ReviewContactDetailsView]

          val result = route(application, request).value

          status(result) mustEqual OK
          contentAsString(result) mustEqual view(form.fill(true), contactInformation, NormalMode)(request, messages(application)).toString
        }
      }

      "must return InternalServerError when getSubscription returns None" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))

        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(None))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(GET, reviewContactDetailsRoute)
          val view    = application.injector.instanceOf[ThereIsAProblemView]

          val result = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR
          contentAsString(result) mustEqual view()(request, messages(application)).toString
        }
      }
    }

    "onSubmit" - {
      "must save wrapper with cached contactInformation and redirect to next page when 'true' is submitted" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(subscriptionResponse)))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, reviewContactDetailsRoute)
            .withFormUrlEncodedBody(("value", "true"))

          val uaWithoutPhone = emptyUserAnswers.withPage(
            ReviewContactDetailsPage,
            ReviewContactDetailsPageWrapper(pageAnswer = true, primaryContactDetailsCache = Some(contactInformation))
          )
            .withPage(PrimaryContactNamePage, contactInformation.contactInformation.fullName)
            .withPage(PrimaryContactEmailPage, contactInformation.email)
            .withPage(PrimaryContactHavePhonePage, contactInformation.phone.isDefined)

          val expectedUserAnswers = contactInformation.phone.fold(uaWithoutPhone)(
            num => uaWithoutPhone.withPage(PrimaryContactPhonePage, num)
          )

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url
          verify(mockSessionRepository, times(1)).set(eqTo(expectedUserAnswers))
        }
      }

      "must save wrapper with None for cached contactInformation and redirect to next page when 'false' is submitted" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(subscriptionResponse)))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, reviewContactDetailsRoute)
            .withFormUrlEncodedBody(("value", "false"))

          val expectedUserAnswers = emptyUserAnswers.withPage(
            ReviewContactDetailsPage,
            ReviewContactDetailsPageWrapper(pageAnswer = false, primaryContactDetailsCache = None)
          )

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual onwardRoute.url
          verify(mockSessionRepository, times(1)).set(eqTo(expectedUserAnswers))
        }
      }

      "must return a Bad Request and errors when invalid data is submitted" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(Some(subscriptionResponse)))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request   = FakeRequest(POST, reviewContactDetailsRoute).withFormUrlEncodedBody(("value", ""))
          val boundForm = form.bind(Map("value" -> ""))
          val view      = application.injector.instanceOf[ReviewContactDetailsView]

          val result = route(application, request).value

          status(result) mustEqual BAD_REQUEST
          contentAsString(result) mustEqual view(boundForm, contactInformation, NormalMode)(request, messages(application)).toString
          verify(mockSessionRepository, times(0)).set(any())
        }
      }

      "must return InternalServerError when getSubscription returns None on POST" in {
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
        when(mockSubscriptionService.getSubscription(eqTo(subscriptionId))(any[HeaderCarrier](), any[ExecutionContext]()))
          .thenReturn(Future.successful(None))

        val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
          .overrides(
            bind[SubscriptionService].toInstance(mockSubscriptionService),
            bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, reviewContactDetailsRoute).withFormUrlEncodedBody(("value", "true"))
          val view    = application.injector.instanceOf[ThereIsAProblemView]

          val result = route(application, request).value

          status(result) mustEqual INTERNAL_SERVER_ERROR
          contentAsString(result) mustEqual view()(request, messages(application)).toString
          verify(mockSessionRepository, times(0)).set(any())
        }
      }
    }
  }

}

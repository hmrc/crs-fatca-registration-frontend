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
import generators.ModelGenerators
import helpers.JsonFixtures.subscriptionId
import models.NormalMode
import models.subscription.response.OrganisationRegistrationType
import org.mockito.ArgumentMatchers.any
import org.mockito.MockitoSugar.when
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.AffinityGroup
import views.html.provideContactDetails.ContactDetailsNeededView

import scala.concurrent.Future

class ContactDetailsNeededControllerSpec extends SpecBase with ModelGenerators {

  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
    .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))

  "ContactDetailsNeededController Controller" - {
    when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(emptyUserAnswers)))
    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).overrides(
        bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction)
      ).build()

      running(application) {
        val request = FakeRequest(GET, routes.ContactDetailsNeededController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[ContactDetailsNeededView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(
          routes.ReviewContactDetailsController.onPageLoad(NormalMode).url
        )(request, messages(application)).toString
      }
    }
  }

}

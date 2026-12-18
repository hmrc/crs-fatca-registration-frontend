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

package controllers.provideContactDetails

import base.SpecBase
import controllers.actions.{FakeSubscriptionIdRetrievalAction, SubscriptionIdRetrievalAction}
import helpers.JsonFixtures.subscriptionId
import models.subscription.response.OrganisationRegistrationType
import org.jsoup.Jsoup
import org.mockito.ArgumentMatchers.any
import org.mockito.MockitoSugar.{reset, when}
import pages.provideContactDetails.PrimaryContactEmailPage
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.AffinityGroup
import views.html.provideContactDetails.DetailsUpdatedView

import scala.concurrent.Future

class DetailsUpdatedControllerSpec extends SpecBase {

  private val mockSubscriptionIdRetrievalAction = mock[SubscriptionIdRetrievalAction]

  override def beforeEach(): Unit = {
    reset(mockSessionRepository)
    super.beforeEach()
  }

  "detailsUpdated Controller" - {

    when(mockSubscriptionIdRetrievalAction.apply(Some(OrganisationRegistrationType)))
      .thenReturn(new FakeSubscriptionIdRetrievalAction(subscriptionId, injectedParsers, AffinityGroup.Organisation))

    "must return OK and the correct view for a GET" in {

      val primaryEmail   = "test@test.com"
      val secondaryEmail = "test2@test.com"
      val emails         = s"$primaryEmail and $secondaryEmail"
      val ua             = emptyUserAnswers.withPage(PrimaryContactEmailPage, primaryEmail)
      when(mockSessionRepository.get(any())).thenReturn(Future.successful(Some(ua)))
      val application = applicationBuilder(userAnswers = Some(ua))
        .overrides(bind[SubscriptionIdRetrievalAction].toInstance(mockSubscriptionIdRetrievalAction))
        .build()

      running(application) {
        val request = FakeRequest(GET, controllers.provideContactDetails.routes.DetailsUpdatedController.onPageLoad().url)
          .withSession(
            "primaryContact"   -> primaryEmail,
            "secondaryContact" -> secondaryEmail
          )
        val view = application.injector.instanceOf[DetailsUpdatedView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(emails)(request, messages(application)).toString

        val page = Jsoup.parse(contentAsString(result))
        page.getElementsContainingText("Manage your CRS and FATCA reports").toString
          .must(include(controllers.routes.IndexController.onPageLoad.url))
      }
    }
  }

}

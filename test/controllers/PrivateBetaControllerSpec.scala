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
import config.FrontendAppConfig
import controllers.actions.{FakeFailingAuthConnector, PrivateBetaAccess}
import org.mockito.Mockito.{reset, verify, verifyNoInteractions, when}
import play.api.inject.bind
import play.api.mvc.Results.Redirect
import play.api.test.FakeRequest
import play.api.test.Helpers._
import uk.gov.hmrc.auth.core._
import uk.gov.hmrc.auth.core.authorise.Predicate
import uk.gov.hmrc.auth.core.retrieve.{~, Retrieval}
import uk.gov.hmrc.http.HeaderCarrier
import views.html.ServiceUnavailableView

import scala.concurrent.{ExecutionContext, Future}

class PrivateBetaControllerSpec extends SpecBase {

  private val mockPrivateBetaAccess = mock[PrivateBetaAccess]

  private val password = "password"

  private val privateBetaUrl =
    routes.PrivateBetaController.onPageLoad(Some(password)).url

  private val unavailableUrl =
    routes.PrivateBetaController.unavailable().url

  override def beforeEach(): Unit = {
    super.beforeEach()
    reset(mockPrivateBetaAccess)
  }

  private def privateBetaApplication(
    authConnector: AuthConnector,
    enabled: Boolean = true
  ) =
    applicationBuilder(userAnswers = None)
      .configure(
        "features.privateBetaEnabled" -> enabled,
        "features.privateBetaPass"    -> password
      )
      .overrides(
        bind[AuthConnector].toInstance(authConnector),
        bind[PrivateBetaAccess].toInstance(mockPrivateBetaAccess)
      )
      .build()

  "PrivateBetaController" - {

    "onPageLoad" - {

      "must redirect to the index page when private beta is disabled" in {

        val application = privateBetaApplication(
          new FakePrivateBetaAuthConnector(),
          enabled = false
        )

        running(application) {
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(None).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.IndexController.onPageLoad.url

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must redirect to the service unavailable page when no password is supplied" in {

        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())

        running(application) {
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(None).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe unavailableUrl

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must redirect to the service unavailable page when an incorrect password is supplied" in {

        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())

        running(application) {
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(Some("incorrect")).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe unavailableUrl

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must save private beta access and redirect to the index page when the password is correct and the user is not enrolled" in {

        when(mockPrivateBetaAccess.remember(userAnswersId))
          .thenReturn(Future.successful(true))

        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())

        running(application) {
          val request = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.IndexController.onPageLoad.url

          verify(mockPrivateBetaAccess).remember(userAnswersId)
        }
      }

      "must redirect to the service unavailable page when private beta access cannot be saved" in {

        when(mockPrivateBetaAccess.remember(userAnswersId))
          .thenReturn(Future.successful(false))

        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())

        running(application) {
          val request = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe unavailableUrl

          verify(mockPrivateBetaAccess).remember(userAnswersId)
        }
      }

      "must redirect an already enrolled user to the FI Management private beta URL" in {

        val enrolments = Enrolments(
          Set(
            Enrolment("HMRC-FATCA-ORG")
              .withIdentifier("FATCAID", "123456789")
          )
        )

        val application = privateBetaApplication(
          new FakePrivateBetaAuthConnector(enrolments = enrolments)
        )

        running(application) {
          val appConfig = application.injector.instanceOf[FrontendAppConfig]
          val request   = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe
            s"${appConfig.crsFatcaFIManagementFrontendUrl}/private-beta?password=$password"

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must redirect to the service unavailable page when the internal ID cannot be retrieved" in {

        val application = privateBetaApplication(
          new FakePrivateBetaAuthConnector(internalId = None)
        )

        running(application) {
          val request = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe unavailableUrl

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must redirect to login when the user has no active session" in {

        val application = privateBetaApplication(
          new FakeFailingAuthConnector(new MissingBearerToken)
        )

        running(application) {
          val appConfig = application.injector.instanceOf[FrontendAppConfig]
          val request   = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value must startWith(appConfig.loginUrl)

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }

      "must redirect to the unauthorised page when authorisation fails" in {

        val application = privateBetaApplication(
          new FakeFailingAuthConnector(new InsufficientEnrolments)
        )

        running(application) {
          val request = FakeRequest(GET, privateBetaUrl)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.UnauthorisedController.onPageLoad.url

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }
    }

    "unavailable" - {

      "must return OK and display the service unavailable view" in {

        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())

        running(application) {
          val request = FakeRequest(GET, unavailableUrl)

          val result = route(application, request).value

          val view = application.injector.instanceOf[ServiceUnavailableView]

          status(result) mustBe OK
          contentAsString(result) mustBe view()(request, messages(application)).toString

          verifyNoInteractions(mockPrivateBetaAccess)
        }
      }
    }
  }

  private class FakePrivateBetaAuthConnector(
    internalId: Option[String] = Some(userAnswersId),
    enrolments: Enrolments = Enrolments(Set.empty)
  ) extends AuthConnector {

    val serviceUrl: String = ""

    override def authorise[A](
      predicate: Predicate,
      retrieval: Retrieval[A]
    )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[A] =
      Future.successful(new ~(internalId, enrolments).asInstanceOf[A])

  }

}

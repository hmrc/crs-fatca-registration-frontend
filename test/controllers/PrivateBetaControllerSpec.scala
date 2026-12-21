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
import controllers.actions.FakeFailingAuthConnector
import models.UserAnswers
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import pages.PrivateBetaAccessCodePage
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.authorise.Predicate
import uk.gov.hmrc.auth.core.retrieve.{~, Retrieval}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class PrivateBetaControllerSpec extends SpecBase {

  private val password = "password"

  override def beforeEach(): Unit =
    super.beforeEach()

  private def privateBetaApplication(
    authConnector: AuthConnector,
    enabled: Boolean = true
  ) =
    applicationBuilder(userAnswers = Some(emptyUserAnswers))
      .configure(
        "features.privateBetaEnabled" -> enabled,
        "features.privateBetaPass"    -> password
      )
      .overrides(
        bind[AuthConnector].toInstance(authConnector)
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
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(password).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.IndexController.onPageLoad.url
        }
      }

      "must save private beta access and redirect to the index page when the password is correct and the user is not enrolled" in {
        val application = privateBetaApplication(new FakePrivateBetaAuthConnector())
        when(mockSessionRepository.get(any())).thenReturn(Future.successful(None))
        when(mockSessionRepository.set(any())).thenReturn(Future.successful(true))
        running(application) {
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(password).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.IndexController.onPageLoad.url
          val captor: ArgumentCaptor[UserAnswers] = ArgumentCaptor.forClass(classOf[UserAnswers])
          verify(mockSessionRepository).set(captor.capture())
          captor.getValue.get(PrivateBetaAccessCodePage).value mustBe password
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
          val request   = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(password).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe
            s"${appConfig.crsFatcaFIManagementFrontendUrl}/private-beta?password=$password"

        }
      }

      "must redirect to login when the user has no active session" in {

        val application = privateBetaApplication(
          new FakeFailingAuthConnector(new MissingBearerToken)
        )

        running(application) {
          val appConfig = application.injector.instanceOf[FrontendAppConfig]
          val request   = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(password).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value must startWith(appConfig.loginUrl)

        }
      }

      "must redirect to the unauthorised page when authorisation fails" in {

        val application = privateBetaApplication(
          new FakeFailingAuthConnector(new InsufficientEnrolments)
        )

        running(application) {
          val request = FakeRequest(GET, routes.PrivateBetaController.onPageLoad(password).url)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe routes.UnauthorisedController.onPageLoad.url

        }
      }
    }
  }

  private class FakePrivateBetaAuthConnector(
    internalId: Option[String] = Some(userAnswersId),
    enrolments: Enrolments = Enrolments(Set.empty)
  ) extends AuthConnector {

    override def authorise[A](
      predicate: Predicate,
      retrieval: Retrieval[A]
    )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[A] =
      Future.successful(new ~(internalId, enrolments).asInstanceOf[A])

  }

}

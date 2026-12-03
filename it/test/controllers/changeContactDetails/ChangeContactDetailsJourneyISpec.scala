/*
 * Copyright 2023 HM Revenue & Customs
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

import com.github.tomakehurst.wiremock.client.WireMock.*
import helpers.WireMockServerHandler
import org.jsoup.Jsoup
import org.scalatest.OptionValues
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import pages.changeContactDetails.{ChangeContactDetailsInProgressPage, IndividualEmailPage, IndividualHavePhonePage, IndividualPhonePage}
import play.api.Application
import play.api.http.Status.{OK, SEE_OTHER}
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.libs.ws.WSClient
import play.api.mvc.{Session, SessionCookieBaker}
import repositories.SessionRepository

import java.util.UUID

class ChangeContactDetailsJourneyISpec
    extends AnyFreeSpec
    with Matchers
    with OptionValues
    with ScalaFutures
    with IntegrationPatience
    with GuiceOneServerPerSuite
    with WireMockServerHandler {

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .configure(
        "microservice.services.auth.port"              -> server.port(),
        "microservice.services.business-matching.port" -> server.port(),
        "auditing.enabled"                             -> false
      )
      .build()

  "Change contact details" - {

    "must redirect an individual subscription to its own details page and populate the session from the subscription" in {
      val userId         = UUID.randomUUID().toString
      val subscriptionId = "FATCA0000000001"
      val email          = "alex@example.com"
      val phone          = "07700900123"
      val prefix         = "/register-for-crs-and-fatca/change-contact"
      val readPath       = "/crs-fatca-registration/subscription/read-subscription"

      val authResponse = Json.obj(
        "internalId"    -> userId,
        "affinityGroup" -> "Individual",
        "allEnrolments" -> Json.arr(Json.obj(
          "key"         -> "HMRC-FATCA-ORG",
          "identifiers" -> Json.arr(Json.obj("key" -> "FATCAID", "value" -> subscriptionId)),
          "state"       -> "Activated"
        ))
      )
      server.stubFor(post(urlEqualTo("/auth/authorise")).willReturn(okJson(Json.stringify(authResponse))))

      val subscription = Json.obj("success" -> Json.obj("crfaSubscriptionDetails" -> Json.obj(
        "crfaReference" -> subscriptionId,
        "gbUser"        -> true,
        "primaryContact" -> Json.obj(
          "individual" -> Json.obj("firstName" -> "Alex", "lastName" -> "Smith"),
          "email"      -> email,
          "phone"      -> phone
        )
      )))
      server.stubFor(
        post(urlEqualTo(readPath))
          .withRequestBody(equalToJson(Json.stringify(Json.obj("idNumber" -> subscriptionId))))
          .willReturn(okJson(Json.stringify(subscription)))
      )

      val repository = app.injector.instanceOf[SessionRepository]
      val ws         = app.injector.instanceOf[WSClient]
      val session    = Session(Map("authToken" -> "Bearer integration-test", "sessionId" -> s"session-${UUID.randomUUID()}"))
      val cookie     = app.injector.instanceOf[SessionCookieBaker].encodeAsCookie(session)

      def get(path: String) =
        ws.url(s"http://localhost:$port$path")
          .withHttpHeaders("Accept" -> "text/html", "Cookie" -> s"${cookie.name}=${cookie.value}")
          .withFollowRedirects(false)
          .get().futureValue

      try {
        val redirect = get(s"$prefix/organisation/details")
        redirect.status mustBe SEE_OTHER
        redirect.header("Location") mustBe Some(s"$prefix/individual/details")
        repository.get(userId).futureValue mustBe None

        val details = get(redirect.header("Location").value)
        details.status mustBe OK
        Jsoup.parse(details.body).select("main").text() must include(email)

        val saved = repository.get(userId).futureValue.value
        saved.get(IndividualEmailPage) mustBe Some(email)
        saved.get(IndividualHavePhonePage) mustBe Some(true)
        saved.get(IndividualPhonePage) mustBe Some(phone)
        saved.get(ChangeContactDetailsInProgressPage) mustBe Some(true)
      } finally {
        val _ = repository.clear(userId).futureValue
      }
    }
  }

}

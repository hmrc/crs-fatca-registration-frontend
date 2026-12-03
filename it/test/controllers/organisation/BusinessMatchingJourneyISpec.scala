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

package controllers.organisation

import com.github.tomakehurst.wiremock.client.WireMock.*
import helpers.JsonFixtures.{safeId, withIDOrganisationResponse, OrgName}
import helpers.RegisterHelper.addressResponse
import helpers.WireMockServerHandler
import models.{UniqueTaxpayerReference, UserAnswers}
import models.ReporterType.LimitedCompany
import models.matching.OrgRegistrationInfo
import org.jsoup.Jsoup
import org.scalatest.{Assertion, OptionValues, TryValues}
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import pages.*
import play.api.Application
import play.api.http.Status.{NOT_FOUND, OK, SEE_OTHER}
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.libs.json.Json
import play.api.libs.ws.*
import play.api.libs.ws.DefaultBodyWritables.*
import play.api.mvc.{Session, SessionCookieBaker}
import repositories.SessionRepository
import java.net.URI
import scala.jdk.CollectionConverters.*
import java.util.UUID

class BusinessMatchingJourneyISpec
    extends AnyFreeSpec
    with Matchers
    with OptionValues
    with TryValues
    with ScalaFutures
    with IntegrationPatience
    with GuiceOneServerPerSuite
    with WireMockServerHandler {

  private val prefix           = "/register-for-crs-and-fatca/register"
  private val namePath         = s"$prefix/business-name"
  private val confirmationPath = s"$prefix/is-this-your-business"
  private val matchingPath     = "/crs-fatca-registration/registration/organisation/utr"
  private val authPath         = "/auth/authorise"
  private val utr              = UniqueTaxpayerReference("1234567890")
  private val managementUrl    = "http://localhost/fi-management"

  override def fakeApplication(): Application =
    new GuiceApplicationBuilder()
      .configure(
        "microservice.services.auth.port"              -> server.port(),
        "microservice.services.business-matching.port" -> server.port(),
        "urls.crsFatcaFIManagementFrontend"            -> managementUrl,
        "auditing.enabled"                             -> false
      )
      .build()

  private lazy val repository = app.injector.instanceOf[SessionRepository]
  private lazy val ws         = app.injector.instanceOf[WSClient]

  private def request(path: String, cookies: Map[String, String]): WSRequest =
    ws.url(s"http://localhost:$port$path")
      .withFollowRedirects(false)
      .withHttpHeaders(
        "Accept" -> "text/html",
        "Cookie" -> cookies.map {
          case (name, value) => s"$name=$value"
        }.mkString("; ")
      )

  private def sessionCookies: Map[String, String] = {
    val session = Session(
      Map(
        "authToken" -> "Bearer integration-test",
        "sessionId" -> s"session-${UUID.randomUUID()}"
      )
    )
    val cookie = app.injector.instanceOf[SessionCookieBaker].encodeAsCookie(session)
    Map(cookie.name -> cookie.value)
  }

  private def withUser(enrolled: Boolean = false)(test: UserAnswers => Assertion): Assertion = {
    val id = UUID.randomUUID().toString
    val enrolments =
      if (enrolled) Json.arr(Json.obj("key" -> "HMRC-FATCA-ORG", "identifiers" -> Json.arr(), "state" -> "Activated"))
      else Json.arr()

    val auth = Json.obj(
      "internalId"     -> id,
      "affinityGroup"  -> "Organisation",
      "credentialRole" -> "User",
      "allEnrolments"  -> enrolments
    )

    server.stubFor(post(urlEqualTo(authPath)).willReturn(okJson(Json.stringify(auth))))

    try test(UserAnswers(id).set(ReporterTypePage, LimitedCompany).success.value)
    finally {
      val _ = repository.clear(id).futureValue
    }
  }

  "Organisation business matching" - {

    "must submit the business name, display the matched organisation and persist the match" in {
      withUser() {
        initial =>
          val submittedName = "Submitted Trading Ltd"
          repository.set(initial.set(WhatIsYourUTRPage, utr).success.value).futureValue mustBe true
          server.stubFor(post(urlEqualTo(matchingPath)).willReturn(okJson(withIDOrganisationResponse)))

          val cookies  = sessionCookies
          val formPage = request(namePath, cookies).get().futureValue
          formPage.status mustBe OK

          val document = Jsoup.parse(formPage.body, s"http://localhost:$port$namePath")
          val form = Option(document.selectFirst("form:has(input[name=value])"))
            .getOrElse(fail("The business-name page did not render a form containing the value field"))

          val action = URI.create(form.absUrl("action"))
          action.getPath mustBe namePath

          val postPath = action.getRawPath + Option(action.getRawQuery).fold("")(
            query => s"?$query"
          )
          val hiddenFields = form.select("input[type=hidden][name]").asScala.toList
            .groupMap(_.attr("name"))(_.attr("value"))

          val fields = hiddenFields.updated("value", List(submittedName))
          val postCookies = cookies ++ formPage.cookies.map(
            c => c.name -> c.value
          )
          val submitted = request(postPath, postCookies).post(fields).futureValue

          submitted.status mustBe SEE_OTHER
          val location = submitted.header("Location").value
          location mustBe confirmationPath

          val confirmed = request(location,
                                  postCookies ++ submitted.cookies.map(
                                    c => c.name -> c.value
                                  )
          )
            .get()
            .futureValue

          confirmed.status mustBe OK
          Jsoup.parse(confirmed.body).select("main p").eachText().contains(OrgName) mustBe true

          server.verify(
            1,
            postRequestedFor(urlEqualTo(matchingPath))
              .withRequestBody(matchingJsonPath("$.registerWithIDRequest.requestDetail.IDNumber", equalTo(utr.uniqueTaxPayerReference)))
              .withRequestBody(matchingJsonPath("$.registerWithIDRequest.requestDetail.organisation.organisationName", equalTo(submittedName)))
          )

          val saved = repository.get(initial.id).futureValue.value
          saved.get(BusinessNamePage) mustBe Some(submittedName)
          saved.get(RegistrationInfoPage) mustBe Some(OrgRegistrationInfo(safeId, OrgName, addressResponse))
      }
    }

    "must clear the auto-matched UTR and return to registration type when matching returns 404" in {
      withUser() {
        initial =>
          repository.set(initial.set(AutoMatchedUTRPage, utr).success.value).futureValue mustBe true
          server.stubFor(post(urlEqualTo(matchingPath)).willReturn(aResponse().withStatus(NOT_FOUND)))

          val response = request(confirmationPath, sessionCookies).get().futureValue

          response.status mustBe SEE_OTHER
          response.header("Location").value mustBe s"$prefix/registration-type"

          server.verify(
            1,
            postRequestedFor(urlEqualTo(matchingPath))
              .withRequestBody(matchingJsonPath("$.registerWithIDRequest.requestDetail.IDNumber", equalTo(utr.uniqueTaxPayerReference)))
          )

          val saved = repository.get(initial.id).futureValue.value
          saved.get(AutoMatchedUTRPage) mustBe None
          saved.get(ReporterTypePage) mustBe Some(LimitedCompany)
      }
    }

    "must redirect an enrolled user to FI management before contacting business matching" in {
      withUser(enrolled = true) {
        initial =>
          val answers = initial.set(AutoMatchedUTRPage, utr).success.value
          repository.set(answers).futureValue mustBe true

          val response = request(confirmationPath, sessionCookies).get().futureValue

          response.status mustBe SEE_OTHER
          response.header("Location").value mustBe managementUrl
          server.verify(1, postRequestedFor(urlEqualTo(authPath)))
          server.verify(0, postRequestedFor(urlEqualTo(matchingPath)))
          repository.get(initial.id).futureValue.value.data mustBe answers.data
      }
    }
  }

}

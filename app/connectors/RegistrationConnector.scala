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

package connectors

import cats.data.EitherT
import config.FrontendAppConfig
import models.error.ApiError
import models.error.ApiError.{BadRequestError, NotFoundError, ServiceUnavailableError}
import models.matching.SafeId
import models.register.request.{RegisterWithID, RegisterWithoutID}
import models.register.response.{RegistrationWithIDResponse, RegistrationWithoutIDResponse}
import play.api.Logging
import play.api.http.Status._
import play.api.libs.json.Json
import uk.gov.hmrc.http.HttpReads.Implicits._
import uk.gov.hmrc.http.HttpErrorFunctions.is2xx
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, HttpResponse, StringContextOps}
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue

import java.net.URL
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RegistrationConnector @Inject() (val config: FrontendAppConfig, val http: HttpClientV2) extends Logging {
  val ninoRegistrationPath = "/individual/nino"
  val OrganisationUtrPath  = "/organisation/utr"
  val submissionUrl        = s"${config.businessMatchingUrl}/registration"

  def withIndividualNino(
    registration: RegisterWithID
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): EitherT[Future, ApiError, RegistrationWithIDResponse] =
    registerWithID(registration, url"$submissionUrl/individual/nino")

  def withOrganisationUtr(
    registration: RegisterWithID
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): EitherT[Future, ApiError, RegistrationWithIDResponse] =
    registerWithID(registration, url"$submissionUrl/organisation/utr")

  private def registerWithID(
    registration: RegisterWithID,
    endpoint: URL
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): EitherT[Future, ApiError, RegistrationWithIDResponse] =
    EitherT {
      http
        .post(endpoint)
        .withBody(Json.toJson(registration))
        .execute[HttpResponse]
        .map {
          case responseMessage if is2xx(responseMessage.status) =>
            Right(responseMessage.json.as[RegistrationWithIDResponse])
          case responseMessage =>
            if endpoint.getPath.contains(basePath(ninoRegistrationPath)) || endpoint.getPath.contains(basePath(OrganisationUtrPath)) then
              handleErrorForNinoAndOrgUtrReg(responseMessage)
            else handleError(responseMessage)
        }
    }

  def withIndividualNoId(
    registration: RegisterWithoutID
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[Either[ApiError, SafeId]] =
    registerWithoutID(registration, url"$submissionUrl/individual/noId")

  def withOrganisationNoId(
    registration: RegisterWithoutID
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[Either[ApiError, SafeId]] =
    registerWithoutID(registration, url"$submissionUrl/organisation/noId")

  private def registerWithoutID(
    registration: RegisterWithoutID,
    endpoint: URL
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[Either[ApiError, SafeId]] =
    http.post(endpoint)
      .withBody(Json.toJson(registration))
      .execute[HttpResponse]
      .map {
        case responseMessage if is2xx(responseMessage.status) =>
          responseMessage.json.as[RegistrationWithoutIDResponse].registerWithoutIDResponse.safeId match {
            case Some(safeId) => Right(safeId)
            case _ =>
              logger.warn(s"Error in registration with $endpoint: safeId is missing.")
              Left(NotFoundError)
          }
        case responseMessage => handleError(responseMessage)
      }

  private def handleError[A](responseMessage: HttpResponse): Either[ApiError, A] =
    responseMessage.status match {
      case NOT_FOUND =>
        Left(NotFoundError)
      case BAD_REQUEST =>
        Left(BadRequestError)
      case _ =>
        Left(ServiceUnavailableError)
    }

  private def handleErrorForNinoAndOrgUtrReg[A](responseMessage: HttpResponse): Either[ApiError, A] =
    responseMessage.status match {
      case NOT_FOUND =>
        Left(NotFoundError)
      case BAD_REQUEST =>
        Left(BadRequestError)
      case INTERNAL_SERVER_ERROR
          if (Json.parse(responseMessage.body) \ "errorDetail" \ "errorCode").asOpt[String].contains("503") &&
            (Json.parse(responseMessage.body) \ "errorDetail" \ "sourceFaultDetail" \ "detail").asOpt[Seq[String]].contains(Seq(
              "001 - Request could not be processed"
            )) =>
        Left(NotFoundError)
      case _ =>
        Left(ServiceUnavailableError)
    }

  private def basePath(path: String) = s"/crs-fatca-registration/registration$path"
}

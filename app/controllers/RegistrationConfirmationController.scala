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

package controllers

import controllers.actions.*
import models.UserAnswers
import pages.changeContactDetails.OrganisationSecondContactEmailPage
import pages.{ContactEmailPage, IndContactEmailPage, SecondContactEmailPage, SubscriptionIDPage}
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.libs.json.Json
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.AuditService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.{PageUnavailableView, RegistrationConfirmationView}
import config.FrontendAppConfig
import models.UserAnswers
import pages.PrivateBetaAccessCodePage
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RegistrationConfirmationController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  standardActionSets: StandardActionSets,
  val controllerComponents: MessagesControllerComponents,
  view: RegistrationConfirmationView,
  errorView: PageUnavailableView,
  auditService: AuditService,
  appConfig: FrontendAppConfig
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport {

  def onPageLoad: Action[AnyContent] = standardActionSets.identifiedWithoutEnrolmentCheckAndWithoutRedirect() async {
    implicit request =>
      val firstContactEmail  = extractFirstContactEmail(request.userAnswers)
      val secondContactEmail = extractSecondContactEmail(request.userAnswers)

      for {
        subscriptionId <- Future.successful(request.userAnswers.get(SubscriptionIDPage))
        clearSession   <- clearRegistrationAnswers(request.userAnswers)
      } yield (subscriptionId, firstContactEmail, clearSession) match {
        case (Some(fatcaId), Some(email), true) =>
          auditService.sendCreateRegistration(request.userAnswers, fatcaId, request.affinityGroup)
          Ok(view(fatcaId.value, email, secondContactEmail))

        case _ => Ok(errorView(routes.IndexController.onPageLoad.url))
      }
  }

  private def clearRegistrationAnswers(userAnswers: UserAnswers): Future[Boolean] = {
    val clearedAnswers = userAnswers.copy(data = Json.obj())

    userAnswers.get(PrivateBetaAccessCodePage) match {
      case Some(password) if appConfig.privateBetaEnabled =>
        Future.fromTry(clearedAnswers.set(PrivateBetaAccessCodePage, password))
          .flatMap(sessionRepository.set)
      case _ =>
        sessionRepository.set(clearedAnswers)
    }
  }

  private def extractFirstContactEmail(userAnswers: UserAnswers): Option[String] =
    userAnswers
      .get(ContactEmailPage)
      .orElse(userAnswers.get(IndContactEmailPage))
      .flatMap(optionalNonEmpty)

  private def extractSecondContactEmail(userAnswers: UserAnswers): Option[String] =
    userAnswers
      .get(OrganisationSecondContactEmailPage)
      .orElse(userAnswers.get(SecondContactEmailPage))
      .flatMap(optionalNonEmpty)

  private def optionalNonEmpty(value: String): Option[String] =
    Option(value)
      .map(_.trim)
      .filter(_.nonEmpty)

}

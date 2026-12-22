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

import config.FrontendAppConfig
import models.UserAnswers
import pages.PrivateBetaAccessCodePage
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals
import uk.gov.hmrc.auth.core.retrieve.~
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.ServiceUnavailableView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PrivateBetaController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  override val authConnector: AuthConnector,
  config: FrontendAppConfig,
  sessionRepository: SessionRepository,
  view: ServiceUnavailableView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with AuthorisedFunctions
    with I18nSupport {

  def onPageLoad(password: String): Action[AnyContent] = Action.async {
    implicit request =>
      if (!config.privateBetaEnabled) {
        Future.successful(Redirect(routes.IndexController.onPageLoad))
      } else {
        authorised().retrieve(Retrievals.internalId and Retrievals.allEnrolments) {

          case Some(internalId) ~ enrolments
              if enrolments.enrolments.exists(_.key == config.enrolmentKey) =>
            for {
              updatedAnswers <- Future.fromTry(
                UserAnswers(internalId)
                  .set(PrivateBetaAccessCodePage, password)
              )
              _ <- sessionRepository.set(updatedAnswers)
            } yield Redirect(
              s"${config.crsFatcaFIManagementFrontendUrl}/private-beta",
              Map("password" -> Seq(password))
            )

          case Some(internalId) ~ _ =>
            for {
              existingAnswers <- sessionRepository.get(internalId)
              updatedAnswers <- Future.fromTry(
                existingAnswers.getOrElse(UserAnswers(internalId))
                  .set(PrivateBetaAccessCodePage, password)
              )
              _ <- sessionRepository.set(updatedAnswers)
            } yield Redirect(routes.IndexController.onPageLoad)
        } recover {
          case _: NoActiveSession =>
            val continueUrl = routes.PrivateBetaController.onPageLoad(password).url
            Redirect(config.loginUrl, Map("continue" -> Seq(continueUrl)))

          case _: AuthorisationException =>
            Redirect(routes.UnauthorisedController.onPageLoad)
        }
      }
  }

  def unavailable(): Action[AnyContent] = Action {
    implicit request =>
      Ok(view())
  }

}

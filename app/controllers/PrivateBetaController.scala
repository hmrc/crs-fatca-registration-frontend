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
import controllers.actions.PrivateBetaAccess
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals
import uk.gov.hmrc.auth.core.retrieve.~
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import views.html.ServiceUnavailableView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PrivateBetaController @Inject() (
  val controllerComponents: MessagesControllerComponents,
  override val authConnector: AuthConnector,
  config: FrontendAppConfig,
  privateBetaAccess: PrivateBetaAccess,
  view: ServiceUnavailableView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with AuthorisedFunctions
    with I18nSupport {

  def onPageLoad(password: Option[String]): Action[AnyContent] = Action.async {
    implicit request =>

      implicit val hc: HeaderCarrier =
        HeaderCarrierConverter.fromRequestAndSession(request, request.session)

      if (!config.privateBetaEnabled) {
        Future.successful(Redirect(routes.IndexController.onPageLoad))
      } else if (
        config.privateBetaPassword.trim.isEmpty ||
        !password.contains(config.privateBetaPassword)
      ) {
        Future.successful(Redirect(routes.PrivateBetaController.unavailable()))
      } else {
        authorised().retrieve(Retrievals.internalId and Retrievals.allEnrolments) {

          case Some(_) ~ enrolments
              if enrolments.enrolments.exists(_.key == config.enrolmentKey) =>
            Future.successful(
              Redirect(
                s"${config.crsFatcaFIManagementFrontendUrl}/private-beta",
                Map("password" -> Seq(config.privateBetaPassword))
              )
            )

          case Some(internalId) ~ _ =>
            privateBetaAccess.remember(internalId).map {
              case true  => Redirect(routes.IndexController.onPageLoad)
              case false => Redirect(routes.PrivateBetaController.unavailable())
            }

          case _ =>
            Future.successful(Redirect(routes.PrivateBetaController.unavailable()))

        } recover {
          case _: NoActiveSession =>
            Redirect(config.loginUrl, Map("continue" -> Seq(config.loginContinueUrl)))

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

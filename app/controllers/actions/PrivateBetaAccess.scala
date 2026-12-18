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

package controllers.actions

import config.FrontendAppConfig
import controllers.routes
import models.UserAnswers
import pages.PrivateBetaAccessCodePage
import play.api.mvc.Result
import play.api.mvc.Results.Redirect
import repositories.SessionRepository

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PrivateBetaAccess @Inject() (
  config: FrontendAppConfig,
  sessionRepository: SessionRepository
)(implicit ec: ExecutionContext) {

  def isAuthorisedPrivateBetaUser(userId: String): Future[Boolean] =
    if (!config.privateBetaEnabled) {
      Future.successful(true)
    } else {
      sessionRepository.get(userId).map {
        _.exists(
          _.get(PrivateBetaAccessCodePage).contains(config.privateBetaPassword)
        )
      }
    }

  def savePrivateBetaAccess(userId: String, password: String): Future[Boolean] =
    if (password.nonEmpty && password == config.privateBetaPassword) {
      for {
        existingAnswers <- sessionRepository.get(userId)
        updatedAnswers <- Future.fromTry(
          existingAnswers.getOrElse(UserAnswers(userId))
            .set(PrivateBetaAccessCodePage, password)
        )
        saved <- sessionRepository.set(updatedAnswers)
      } yield saved
    } else {
      Future.successful(false)
    }

  def check(userId: String)(block: => Future[Result]): Future[Result] =
    isAuthorisedPrivateBetaUser(userId).flatMap {
      case true  => block
      case false => Future.successful(Redirect(routes.PrivateBetaController.unavailable()))
    }

}

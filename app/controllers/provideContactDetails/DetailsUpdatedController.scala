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

import controllers.actions.*
import pages.provideContactDetails.{PrimaryContactEmailPage, ProvideSecondContactEmailPage}
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.provideContactDetails.DetailsUpdatedView

import javax.inject.Inject

class DetailsUpdatedController @Inject() (
  override val messagesApi: MessagesApi,
  standardActionSets: StandardActionSets,
  val controllerComponents: MessagesControllerComponents,
  view: DetailsUpdatedView
) extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent() {
    implicit request =>
      request.userAnswers.get(PrimaryContactEmailPage) match {
        case Some(email) =>
          val emails = request.userAnswers.get(ProvideSecondContactEmailPage)
            .fold(email)(
              secondary => s"$email and $secondary"
            )
          Ok(view(emails))
        case None =>
          logger.error("Primary contact details are not present")
          Redirect(controllers.routes.JourneyRecoveryController.onPageLoad())
      }
  }

}

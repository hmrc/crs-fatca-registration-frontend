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

package controllers.provideContactDetails

import controllers.Execution.trampoline
import controllers.actions.*
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import services.SubscriptionService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import viewmodels.govuk.all.SummaryListViewModel
import viewmodels.govuk.summarylist.FluentSummaryList
import viewmodels.provideContactDetails.CheckAnswersViewModel
import views.html.ProvideContactCheckAnswersView

import javax.inject.Inject

class ProvideContactCheckAnswersController @Inject() (
  override val messagesApi: MessagesApi,
  standardActionSets: StandardActionSets,
  val controllerComponents: MessagesControllerComponents,
  subscriptionService: SubscriptionService,
  view: ProvideContactCheckAnswersView
) extends FrontendBaseController with I18nSupport {

  def onPageLoad: Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent() {
    implicit request =>
      val firstContactSummary  = SummaryListViewModel(CheckAnswersViewModel.firstContactRows(request.userAnswers)).withCssClass("govuk-!-margin-bottom-0")
      val secondContactSummary = SummaryListViewModel(CheckAnswersViewModel.secondContactRows(request.userAnswers)).withCssClass("govuk-!-margin-bottom-0")
      Ok(view(firstContactSummary, secondContactSummary))
  }

  def onSubmit(): Action[AnyContent] =
    standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
      implicit request =>
        subscriptionService.updateMigratedContactDetails(request.userAnswers, request.subscriptionId)
          .map(
            _ => Redirect(controllers.provideContactDetails.routes.DetailsUpdatedController.onPageLoad())
          )
    }

}

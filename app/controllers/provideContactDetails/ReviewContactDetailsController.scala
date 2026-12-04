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

import controllers.actions.StandardActionSets
import controllers.provideContactDetails.routes
import forms.provideContactDetails.ProvideContactDetailsYesNoProvider
import models.{Mode, ReviewContactDetailsPageWrapper}
import navigation.Navigator
import pages.provideContactDetails.ReviewContactDetailsPage
import play.api.Logging
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import services.SubscriptionService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.ThereIsAProblemView
import views.html.provideContactDetails.ReviewContactDetailsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ReviewContactDetailsController @Inject() (
                                                 override val messagesApi: MessagesApi,
                                                 standardActionSets: StandardActionSets,
                                                 formProvider: ProvideContactDetailsYesNoProvider,
                                                 val controllerComponents: MessagesControllerComponents,
                                                 view: ReviewContactDetailsView,
                                                 errorView: ThereIsAProblemView,
                                                 navigator: Navigator,
                                                 sessionRepository: SessionRepository,
                                                 subscriptionService: SubscriptionService
                                               )(implicit executionContext: ExecutionContext) extends FrontendBaseController with I18nSupport with Logging {

  private lazy val form: Form[Boolean] = formProvider("reviewContactDetails.error.required")

  def onPageLoad(mode: Mode): Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
    implicit request =>
      subscriptionService.getSubscription(request.subscriptionId).map{
        case Some(subscriptionResponse) =>
          val contactInformation = subscriptionResponse.success.crfaSubscriptionDetails.primaryContact
          val filledForm = request.userAnswers.get(ReviewContactDetailsPage).fold(form) { wrapper =>
            form.fill(wrapper.pageAnswer)
          }
          Ok(view(filledForm, contactInformation, mode))
        case None =>
          logger.warn(s"ReviewContactDetailsController.onPageLoad: Failed to retrieve subscription for ${request.subscriptionId.value}")
          InternalServerError(errorView())
      }
  }

  def onSubmit(mode: Mode): Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
    implicit request =>
      subscriptionService.getSubscription(request.subscriptionId).flatMap {
        case Some(subscriptionResponse) =>
          val contactInformation = subscriptionResponse.success.crfaSubscriptionDetails.primaryContact
          
          form.bindFromRequest().fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors, contactInformation, mode))),
          value =>
            for {
              updatedAnswers                 <- Future.fromTry(request.userAnswers.set(
                ReviewContactDetailsPage,
                ReviewContactDetailsPageWrapper(value, if value then Some(contactInformation) else None)
              ))
              _                              <- sessionRepository.set(updatedAnswers)
            } yield {
              Redirect(navigator.nextPage(ReviewContactDetailsPage, mode, updatedAnswers))
            }
        )
        case None =>
          logger.warn(s"ReviewContactDetailsController.onSubmit: Failed to retrieve subscription for ${request.subscriptionId.value}")
          Future.successful(InternalServerError(errorView()))
      }
    
      //if no go to fill primary contact journey page answer for each page then fill
      //on CYA page if ReviewContactDetailsPage page answers yes get from cache if no get from individual page answers
  }

}

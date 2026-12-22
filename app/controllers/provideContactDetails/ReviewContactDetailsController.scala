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
import forms.provideContactDetails.ProvideContactDetailsYesNoProvider
import models.subscription.request.{fullName, ContactInformation}
import models.{Mode, ReviewContactDetailsPageWrapper, UserAnswers}
import navigation.Navigator
import pages.provideContactDetails.{
  PrimaryContactEmailPage,
  PrimaryContactHavePhonePage,
  PrimaryContactNamePage,
  PrimaryContactPhonePage,
  ReviewContactDetailsPage
}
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
import scala.util.Try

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
      subscriptionService.getSubscription(request.subscriptionId).map {
        case Some(subscriptionResponse) =>
          val contactInformation = subscriptionResponse.success.crfaSubscriptionDetails.primaryContact
          val filledForm = request.userAnswers.get(ReviewContactDetailsPage).fold(form) {
            wrapper =>
              form.fill(wrapper.pageAnswer)
          }
          Ok(view(filledForm, contactInformation, mode))
        case None =>
          logger.error(s"ReviewContactDetailsController.onPageLoad: Failed to retrieve subscription for ${request.subscriptionId.value}")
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
                updatedAnswers <- Future.fromTry(request.userAnswers.set(
                  ReviewContactDetailsPage,
                  ReviewContactDetailsPageWrapper(value, if value then Some(contactInformation) else None)
                ))
                finalAnswers <-
                  if value then
                    updatePrimaryContactDetails(updatedAnswers, contactInformation)
                  else
                    Future.successful(updatedAnswers)

                _ <- sessionRepository.set(finalAnswers)
              } yield Redirect(navigator.nextPage(ReviewContactDetailsPage, mode, updatedAnswers))
          )
        case None =>
          logger.error(s"ReviewContactDetailsController.onSubmit: Failed to retrieve subscription for ${request.subscriptionId.value}")
          Future.successful(InternalServerError(errorView()))
      }
  }

  private def updatePrimaryContactDetails(
    userAnswers: UserAnswers,
    contactInformation: ContactInformation
  ): Future[UserAnswers] = {

    val contactName  = contactInformation.contactInformation.fullName
    val contactEmail = contactInformation.email
    val contactPhone = contactInformation.phone

    for {
      uaWithName <- Future.fromTry(
        userAnswers.set(PrimaryContactNamePage, contactName)
      )
      uaWithEmail <- Future.fromTry(
        uaWithName.set(PrimaryContactEmailPage, contactEmail)
      )
      uaWithHavePhone <- Future.fromTry(
        uaWithEmail.set(PrimaryContactHavePhonePage, contactPhone.isDefined)
      )
      mayBeWithPhone <- Future.fromTry(
        contactPhone.fold(Try(uaWithHavePhone)) {
          phone =>
            uaWithHavePhone.set(PrimaryContactPhonePage, phone)
        }
      )
    } yield mayBeWithPhone
  }

}

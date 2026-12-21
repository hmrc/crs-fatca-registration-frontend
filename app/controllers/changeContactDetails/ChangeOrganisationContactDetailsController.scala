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

package controllers.changeContactDetails

import config.FrontendAppConfig
import controllers.actions.*
import controllers.{routes, ContactDetailsMissingController}
import models.requests.DataRequestWithUserAnswers
import models.subscription.response.{DisplaySubscriptionResponse, OrganisationRegistrationType}
import models.{CheckMode, UserAnswers}
import pages.*
import pages.changeContactDetails.*
import play.api.Logging
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents, Result}
import repositories.SessionRepository
import services.{AuditService, SubscriptionService}
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import utils.{ChangeOrganisationContactDetailsHelper, CheckYourAnswersValidator}
import viewmodels.govuk.summarylist.*
import views.html.ThereIsAProblemView
import views.html.changeContactDetails.ChangeOrganisationContactDetailsView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

class ChangeOrganisationContactDetailsController @Inject() (
  override val messagesApi: MessagesApi,
  frontendAppConfig: FrontendAppConfig,
  standardActionSets: StandardActionSets,
  subscriptionService: SubscriptionService,
  sessionRepository: SessionRepository,
  val controllerComponents: MessagesControllerComponents,
  view: ChangeOrganisationContactDetailsView,
  errorView: ThereIsAProblemView,
  auditService: AuditService
)(implicit executionContext: ExecutionContext) extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad: Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
    implicit request =>
      subscriptionService.getSubscription(request.subscriptionId).flatMap {
        case Some(subscriptionResponse) =>
          if (request.userAnswers.get(ChangeContactDetailsInProgressPage).isEmpty) {
            subscriptionService.populateUserAnswersFromOrgSubscription(request.userAnswers, subscriptionResponse.success) match {
              case Some(userAnswers) =>
                val response = for {
                  updatedUserAnswers <- Future.fromTry(userAnswers.set(ChangeContactDetailsInProgressPage, true))
                  _                  <- sessionRepository.set(updatedUserAnswers)
                } yield createResponsePage(updatedUserAnswers, subscriptionResponse)
                response.flatten
              case _ =>
                logger.warn(s"Failed to populate user answers from subscription response for ${request.subscriptionId.value}")
                Future.successful(InternalServerError(errorView()))
            }
          } else {
            createResponsePage(request.userAnswers, subscriptionResponse)
          }
        case None =>
          logger.warn(s"Failed to retrieve subscription for ${request.subscriptionId.value}")
          Future.successful(InternalServerError(errorView()))
      }
  }

  def onSubmit: Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
    implicit request =>
      subscriptionService.updateContactDetailsWithAuditData(
        request.subscriptionId,
        request.userAnswers,
        OrganisationRegistrationType
      ).map {
        case Some(update) =>
          try
            auditService.buildOrganisationUpdateContactDetails(
              update.original,
              update.updated,
              request.subscriptionId,
              request.affinityGroup
            ).foreach {
              auditRequest =>
                auditService.sendUpdateContactDetails(auditRequest)
            }
          catch {
            case NonFatal(exception) =>
              logger.error("Unable to initiate UpdateContactDetails audit event", exception)
          }

          if (frontendAppConfig.privateBetaEnabled) {
            request.userAnswers.get(PrivateBetaAccessCodePage) match {
              case Some(password) =>
                Future.fromTry(
                  UserAnswers(request.userId).set(PrivateBetaAccessCodePage, password)
                ).flatMap(sessionRepository.set)

              case None =>
                sessionRepository.clear(request.userId)
            }
          } else {
            sessionRepository.clear(request.userId)
          }

          Redirect(controllers.routes.DetailsUpdatedController.onPageLoad())

        case None =>
          InternalServerError(errorView())
      }
  }

  private def createResponsePage(
    userAnswers: UserAnswers,
    subscriptionResponse: DisplaySubscriptionResponse
  )(implicit request: DataRequestWithUserAnswers[AnyContent]): Future[Result] = {
    val helper               = new ChangeOrganisationContactDetailsHelper(userAnswers)
    val primaryContactList   = SummaryListViewModel(helper.changeOrganisationPrimaryContactDetails)
    val secondaryContactList = SummaryListViewModel(helper.changeOrganisationSecondaryContactDetails)

    subscriptionService.checkIfOrgContactDetailsHasChanged(subscriptionResponse, userAnswers) match {
      case Some(hasChanges) => validateAnswers(userAnswers) {
          Future.successful(Ok(view(primaryContactList, secondaryContactList, frontendAppConfig, hasChanges)))
        }
      case _ => Future.successful(InternalServerError(errorView()))
    }
  }

  private def validateAnswers(userAnswers: UserAnswers)(f: => Future[Result]): Future[Result] =
    CheckYourAnswersValidator(userAnswers).validateOrgChangeContactDetails match {
      case Nil => f
      case result if missingSecondContact(result) =>
        Future.successful(Redirect(routes.ContactDetailsMissingController.onPageLoad(
        )).flashing(
          ContactDetailsMissingController.continueUrlKey -> controllers.changeContactDetails.routes.OrganisationHaveSecondContactController.onPageLoad(
            CheckMode
          ).url
        ))
      case _ => Future.successful(Redirect(routes.ContactDetailsMissingController.onPageLoad()).flashing(
          ContactDetailsMissingController.continueUrlKey -> controllers.changeContactDetails.routes.OrganisationContactNameController.onPageLoad(CheckMode).url
        ))
    }

  private def missingSecondContact(missingPages: Seq[Page]) =
    missingPages.headOption.exists(
      Seq(
        OrganisationHaveSecondContactPage,
        OrganisationSecondContactNamePage,
        OrganisationSecondContactEmailPage,
        OrganisationSecondContactHavePhonePage,
        OrganisationSecondContactPhonePage
      ).contains(_)
    )

}

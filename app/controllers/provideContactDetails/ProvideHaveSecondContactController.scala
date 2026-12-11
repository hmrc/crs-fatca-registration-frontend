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
import forms.HaveSecondContactFormProvider
import models.Mode
import models.subscription.request.fullName
import navigation.Navigator
import pages.provideContactDetails.{ProvideHaveSecondContactPage, ReviewContactDetailsPage}
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.provideContactDetails.ProvideHaveSecondContactView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ProvideHaveSecondContactController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  standardActionSets: StandardActionSets,
  formProvider: HaveSecondContactFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: ProvideHaveSecondContactView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with ProvideContactDetailsHelper {

  private val form: Form[Boolean] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] =
    standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
      implicit request =>
        val userAnswers  = request.userAnswers
        val preparedForm = userAnswers.get(ProvideHaveSecondContactPage).fold(form)(form.fill)

        lazy val getManualPrimaryContactName = getFirstContactName(userAnswers)
        val contactName = userAnswers.get(ReviewContactDetailsPage).fold(getManualPrimaryContactName)(
          wrapper =>
            if (wrapper.pageAnswer) {
              wrapper.primaryContactDetailsCache.fold(getManualPrimaryContactName)(_.contactInformation.fullName)
            } else {
              getManualPrimaryContactName
            }
        )
        Future.successful(Ok(view(preparedForm, contactName, mode)))
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
      implicit request =>
        form
          .bindFromRequest()
          .fold(
            formWithErrors => Future.successful(BadRequest(view(formWithErrors, getFirstContactName(request.userAnswers), mode))),
            value =>
              for {
                updatedAnswers <- Future.fromTry(request.userAnswers.set(ProvideHaveSecondContactPage, value))
                _              <- sessionRepository.set(updatedAnswers)
              } yield Redirect(navigator.nextPage(ProvideHaveSecondContactPage, mode, updatedAnswers))
          )
    }

}

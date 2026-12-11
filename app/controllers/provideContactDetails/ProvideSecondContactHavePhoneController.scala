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

import controllers.actions.*
import forms.{ContactHavePhoneFormProvider, SecondContactHavePhoneFormProvider}
import models.Mode
import navigation.Navigator
import pages.provideContactDetails.ProvideSecondContactHavePhonePage
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.provideContactDetails.ProvideSecondContactHavePhoneView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class ProvideSecondContactHavePhoneController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  standardActionSets: StandardActionSets,
  formProvider: ContactHavePhoneFormProvider,
  val controllerComponents: MessagesControllerComponents,
  view: ProvideSecondContactHavePhoneView
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport with ProvideContactDetailsHelper {

  val form: Form[Boolean] = formProvider("provideContactHavePhone.required.key")

  def onPageLoad(mode: Mode): Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent() async {
    implicit request =>
      val preparedForm = request.userAnswers.get(ProvideSecondContactHavePhonePage).fold(form)(form.fill)
      val name         = getSecondContactName(request.userAnswers)

      Future.successful(Ok(view(preparedForm, name, mode)))
  }

  def onSubmit(mode: Mode): Action[AnyContent] = standardActionSets.subscriptionIdWithChangeDetailsRetrievalForOrgOrAgent().async {
    implicit request =>
      lazy val name = getSecondContactName(request.userAnswers)
      form
        .bindFromRequest()
        .fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors, name, mode))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(request.userAnswers.set(ProvideSecondContactHavePhonePage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(navigator.nextPage(ProvideSecondContactHavePhonePage, mode, updatedAnswers))
        )
  }

}

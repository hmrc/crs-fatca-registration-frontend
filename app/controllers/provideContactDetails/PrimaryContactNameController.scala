package controllers.provideContactDetails

import controllers.actions.{CheckForSubmissionAction, StandardActionSets}
import forms.ContactNameFormProvider
import models.Mode
import navigation.Navigator
import pages.ContactNamePage
import pages.provideContactDetails.PrimaryContactNamePage
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.organisation.ContactNameView
import views.html.provideContactDetails.PrimaryContactNameView

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class PrimaryContactNameController @Inject() (
                                               override val messagesApi: MessagesApi,
                                               sessionRepository: SessionRepository,
                                               navigator: Navigator,
                                               standardActionSets: StandardActionSets,
                                               formProvider: ContactNameFormProvider,
                                               val controllerComponents: MessagesControllerComponents,
                                               view: PrimaryContactNameView
                                             )(implicit ec: ExecutionContext)
  extends FrontendBaseController
    with I18nSupport {

  private val form = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (standardActionSets.identifiedWithoutEnrolmentCheckInitialisedData()) async {
    implicit request =>
      val preparedForm = request.userAnswers.get(PrimaryContactNamePage).fold(form)(form.fill)

      Future.successful(Ok(view(preparedForm, mode)))
  }

  def onSubmit(mode: Mode): Action[AnyContent] = standardActionSets.identifiedWithoutEnrolmentCheckInitialisedData().async {
    implicit request =>
      form
        .bindFromRequest()
        .fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors, mode))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(request.userAnswers.set(PrimaryContactNamePage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield Redirect(navigator.nextPage(PrimaryContactNamePage, mode, updatedAnswers))
        )
  }

}

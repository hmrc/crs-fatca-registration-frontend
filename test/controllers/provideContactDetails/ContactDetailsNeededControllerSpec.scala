package controllers.provideContactDetails

import base.SpecBase
import controllers.routes
import play.api.test.FakeRequest
import play.api.test.Helpers.{contentAsString, route, running, status, GET}
import views.html.ContactDetailsNeededView

class ContactDetailsNeededControllerSpec extends SpecBase {

  "ContactDetailsNeededController Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, routes.ContactDetailsNeededController.onPageLoad().url)

        val result = route(application, request).value

        val view = application.injector.instanceOf[ContactDetailsNeededView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(routes.ReviewContactDetailsController.onPageLoad.url)(request, messages(application)).toString
      }
    }
  }

}

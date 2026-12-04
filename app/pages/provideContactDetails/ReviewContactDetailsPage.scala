package pages.provideContactDetails

import models.ReviewContactDetailsPageWrapper
import pages.QuestionPage
import play.api.libs.json.JsPath

object ReviewContactDetailsPage extends QuestionPage[ReviewContactDetailsPageWrapper]{

  override def path: JsPath = JsPath \ toString

  override def toString: String = "reviewContactDetails"
  
}

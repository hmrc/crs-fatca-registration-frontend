package pages.provideContactDetails

import pages.QuestionPage
import play.api.libs.json.JsPath

object PrimaryContactNamePage extends QuestionPage[String] {

  override def path: JsPath = JsPath \ toString

  override def toString: String = "primaryContactName"
}


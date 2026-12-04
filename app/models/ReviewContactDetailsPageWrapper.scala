package models

import models.subscription.request.ContactInformation
import play.api.libs.json.{Json, OFormat}

case class ReviewContactDetailsPageWrapper(pageAnswer: Boolean, primaryContactDetailsCache: Option[ContactInformation])

object ReviewContactDetailsPageWrapper {
  implicit val format: OFormat[ReviewContactDetailsPageWrapper] = Json.format[ReviewContactDetailsPageWrapper]
}
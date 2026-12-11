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

import models.UserAnswers
import pages.provideContactDetails.{PrimaryContactNamePage, ProvideSecondContactNamePage}
import play.api.i18n.Messages

trait ProvideContactDetailsHelper {

  def getFirstContactName(ua: UserAnswers)(implicit messages: Messages): String =
    ua.get(PrimaryContactNamePage).getOrElse(messages("default.firstContact.name"))

  def getSecondContactName(ua: UserAnswers)(implicit messages: Messages): String =
    ua.get(ProvideSecondContactNamePage).getOrElse(messages("default.secondContact.name"))

}

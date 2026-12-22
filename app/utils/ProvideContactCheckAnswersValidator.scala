/*
 * Copyright 2024 HM Revenue & Customs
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

package utils

import models.UserAnswers
import pages.*
import pages.provideContactDetails.*
import play.api.libs.json.Reads

class ProvideContactCheckAnswersValidator(val userAnswers: UserAnswers) {

  private[utils] def checkPage[A](page: QuestionPage[A])(implicit rds: Reads[A]): Option[Page] =
    userAnswers.get(page) match {
      case None => Some(page)
      case _    => None
    }

  private def checkPrimaryPhonePage: Seq[Page] =
    userAnswers.get(PrimaryContactHavePhonePage) match {
      case Some(true)  => checkPage(PrimaryContactPhonePage).toSeq
      case Some(false) => Seq.empty
      case None        => Seq(PrimaryContactHavePhonePage)
    }

  private def checkSecondaryPhonePage: Seq[Page] =
    userAnswers.get(ProvideSecondContactHavePhonePage) match {
      case Some(true)  => checkPage(ProvideSecondContactPhonePage).toSeq
      case Some(false) => Seq.empty
      case None        => Seq(ProvideSecondContactHavePhonePage)
    }

  private def checkSecondaryContactPages: Seq[Page] =
    userAnswers.get(ProvideHaveSecondContactPage) match {
      case Some(true) =>
        Seq(
          checkPage(ProvideSecondContactNamePage),
          checkPage(ProvideSecondContactEmailPage)
        ).flatten ++ checkSecondaryPhonePage

      case Some(false) => Seq.empty

      case None => Seq(ProvideHaveSecondContactPage)
    }

  def validate: Seq[Page] =
    Seq(
      checkPage(PrimaryContactNamePage),
      checkPage(PrimaryContactEmailPage)
    ).flatten ++
      checkPrimaryPhonePage ++
      checkSecondaryContactPages

}

object ProvideContactCheckAnswersValidator {
  def apply(userAnswers: UserAnswers): ProvideContactCheckAnswersValidator = new ProvideContactCheckAnswersValidator(userAnswers)
}

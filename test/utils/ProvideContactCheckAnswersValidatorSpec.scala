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

import base.SpecBase
import org.scalatest.freespec.AnyFreeSpec
import pages.*
import pages.provideContactDetails.*

class ProvideContactCheckAnswersValidatorSpec extends SpecBase {

  "ProvideContactCheckAnswersValidator" - {

    "must return default mandatory pages" in {
      val result = ProvideContactCheckAnswersValidator(emptyUserAnswers).validate
      result mustBe Seq(PrimaryContactNamePage, PrimaryContactEmailPage, PrimaryContactHavePhonePage, ProvideHaveSecondContactPage)
    }

    "must return primary contact phone page" in {
      val answers = emptyUserAnswers.withPage(PrimaryContactHavePhonePage, true)
      val result  = ProvideContactCheckAnswersValidator(answers).validate
      result must contain(PrimaryContactPhonePage)
    }

    "must return secondary contact phone page" in {
      val answers = emptyUserAnswers.withPage(ProvideHaveSecondContactPage, true)
        .withPage(ProvideSecondContactHavePhonePage, true)
      val result = ProvideContactCheckAnswersValidator(answers).validate
      result must contain(ProvideSecondContactPhonePage)
    }

    "must return empty when all default pages are answered" in {
      val answers = emptyUserAnswers
        .withPage(PrimaryContactNamePage, "TestName")
        .withPage(PrimaryContactEmailPage, "TestName@test.com")
        .withPage(PrimaryContactHavePhonePage, false)
        .withPage(ProvideHaveSecondContactPage, false)
      val result = ProvideContactCheckAnswersValidator(answers).validate
      result mustBe Nil
    }

    "must return empty when all pages are answered" in {
      val answers = emptyUserAnswers
        .withPage(PrimaryContactNamePage, "TestName")
        .withPage(PrimaryContactEmailPage, "TestName@test.com")
        .withPage(PrimaryContactHavePhonePage, true)
        .withPage(PrimaryContactPhonePage, "12312312312")
        .withPage(ProvideHaveSecondContactPage, true)
        .withPage(ProvideSecondContactNamePage, "Test2")
        .withPage(ProvideSecondContactEmailPage, "Test2@test.com")
        .withPage(ProvideSecondContactHavePhonePage, true)
        .withPage(ProvideSecondContactPhonePage, "7898989890")
      val result = ProvideContactCheckAnswersValidator(answers).validate
      result mustBe Nil
    }
  }

}

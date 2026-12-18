/*
 * Copyright 2023 HM Revenue & Customs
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

package viewmodels.provideContactDetails

import base.SpecBase
import helpers.JsonFixtures.*
import org.scalatest.prop.TableDrivenPropertyChecks
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import pages.provideContactDetails.*
import play.api.i18n.{Messages, MessagesApi}
import play.api.mvc.AnyContentAsEmpty
import play.api.test.FakeRequest

class CheckAnswersViewModelSpec extends SpecBase with GuiceOneAppPerSuite with TableDrivenPropertyChecks {

  def fakeRequest: FakeRequest[AnyContentAsEmpty.type] = FakeRequest("", "")
  def messagesApi: MessagesApi                         = app.injector.instanceOf[MessagesApi]
  implicit def messages: Messages                      = messagesApi.preferred(fakeRequest)

  "CheckAnswersViewModel" - {

    "must return 3 rows when Primary Have Phone is false" in {
      val userAnswers = emptyUserAnswers
        .withPage(PrimaryContactNamePage, name.fullName)
        .withPage(PrimaryContactEmailPage, TestEmail)
        .withPage(PrimaryContactHavePhonePage, false)
        .withPage(ProvideHaveSecondContactPage, false)

      val result = CheckAnswersViewModel.firstContactRows(userAnswers)

      result.size mustBe 3
    }
    "must return 4 rows when Primary Have Phone is true" in {
      val userAnswers = emptyUserAnswers
        .withPage(PrimaryContactNamePage, name.fullName)
        .withPage(PrimaryContactEmailPage, TestEmail)
        .withPage(PrimaryContactHavePhonePage, true)
        .withPage(PrimaryContactPhonePage, "1234556789")
        .withPage(ProvideHaveSecondContactPage, false)

      val result = CheckAnswersViewModel.firstContactRows(userAnswers)

      result.size mustBe 4
    }
    "must return 1 rows when Have Secondary contact is false" in {
      val userAnswers = emptyUserAnswers
        .withPage(ProvideHaveSecondContactPage, false)

      val result = CheckAnswersViewModel.secondContactRows(userAnswers)

      result.size mustBe 1
    }

    "must return 4 rows when Secondary Have Phone is false" in {
      val userAnswers = emptyUserAnswers
        .withPage(ProvideHaveSecondContactPage, true)
        .withPage(ProvideSecondContactNamePage, name.fullName)
        .withPage(ProvideSecondContactEmailPage, TestEmail)
        .withPage(ProvideSecondContactHavePhonePage, false)

      val result = CheckAnswersViewModel.secondContactRows(userAnswers)

      result.size mustBe 4
    }

    "must return 5 rows when Secondary Have Phone is true" in {
      val userAnswers = emptyUserAnswers
        .withPage(ProvideHaveSecondContactPage, true)
        .withPage(ProvideSecondContactNamePage, name.fullName)
        .withPage(ProvideSecondContactEmailPage, TestEmail)
        .withPage(ProvideSecondContactHavePhonePage, true)
        .withPage(ProvideSecondContactPhonePage, "1234567890")

      val result = CheckAnswersViewModel.secondContactRows(userAnswers)

      result.size mustBe 5
    }

  }

}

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

package services

import cats.data.EitherT
import cats.implicits.*
import cats.syntax.all.*
import connectors.EmailConnector
import models.email.*
import models.error.ApiError
import play.api.Logging
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class EmailService @Inject() (
  emailConnector: EmailConnector
)(implicit ec: ExecutionContext)
    extends Logging {

  final private val regSuccessfulTemplateId   = "crs_fatca_registration_successful"
  final private val migratedContactTemplateId = "crs_fatca_migrated_contact_details_confirmed"

  def sendEmails(contacts: List[ContactEmailInfo])(
    implicit hc: HeaderCarrier
  ): EitherT[Future, ApiError, Unit] =
    sendEmailsWithTemplate(
      contacts,
      regSuccessfulTemplateId,
      contact => Map("name" -> contact.name)
    )

  def sendMigratedContactEmails(
    contacts: List[ContactEmailInfo],
    businessName: String
  )(implicit hc: HeaderCarrier): EitherT[Future, ApiError, Unit] =
    sendEmailsWithTemplate(
      contacts,
      migratedContactTemplateId,
      contact =>
        Map(
          "contactName"  -> contact.name,
          "businessName" -> businessName
        )
    )

  private def sendEmailsWithTemplate(
    contacts: List[ContactEmailInfo],
    templateId: String,
    templateParams: ContactEmailInfo => Map[String, String]
  )(implicit hc: HeaderCarrier): EitherT[Future, ApiError, Unit] =
    if (contacts.isEmpty) {
      logger.warn("EmailService: No contacts to send confirmation emails to")
      EitherT.pure[Future, ApiError](())
    } else {

      val emailTraversable = contacts.traverse {
        contact =>
          emailConnector.sendEmail(contact.email, templateId, templateParams(contact))
      }

      for {
        emailResults <- emailTraversable
      } yield {
        val successCount = emailResults.count(_ == EmailSent)
        val failureCount = emailResults.length - successCount

        if (failureCount > 0) {
          logger.warn(
            s"EmailService: Failed to send $failureCount out of ${emailResults.length} confirmation email(s)"
          )
        }

        logger.info(
          s"EmailService: Successfully sent $successCount out of ${emailResults.length} confirmation email(s)"
        )
      }
    }

}

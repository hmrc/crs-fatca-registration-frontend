package forms.provideContactDetails

import forms.mappings.Mappings
import play.api.data.Form

import javax.inject.Inject

class ProvideContactDetailsYesNoProvider @Inject() extends Mappings {

  def apply(key: String): Form[Boolean] =
    Form(
      "value" -> boolean("reviewContactDetails.error.required")
    )

}

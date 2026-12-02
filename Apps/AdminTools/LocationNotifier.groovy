/*
 *	Location Notifier
 *
 *	Author: J.R. Farrar
 * 
 * V1.0 2020-07-02
 * V1.1 2026-12-01 Ignore the place name while the device says it has departed that place. The OwnTracks
 *                  driver (lpakula 1.9.4) replays a held 'leave' about 90 s after a departure and sets
 *                  location back to the region name, which turned the switch on again for ~18 s.
 * V1.1.1 2026-12-02 Rename evaluate() to checkLocation(): the name called Groovy's built-in Script.evaluate,
 *                  which the hub refuses, so v1.1 threw on every location event and did nothing.
 * 
 */

definition(
  name: "Location Notifier Child",
  namespace: "jrfarrar",
  author: "J.R. Farrar",
  description: "Location Notifier",
  parent: "jrfarrar:Admin tools",    
  iconUrl: "",
  iconX2Url: "",
  iconX3Url: "",
  importUrl: "https://raw.githubusercontent.com/jrfarrar/hubitat/master/Apps/AdminTools/LocationNotifier.groovy"
)


preferences {
page(name: "pageConfig")
}

def pageConfig() {
dynamicPage(name: "", title: "", install: true, uninstall: true, refreshInterval:0) { 
    
  section(getFormat("header-green", "Devices")) {
		  paragraph "- Turn on switch when user arrives at location, turn off when they leave."
	      input (name: "who", type: "capability.presenceSensor", title: "Who?", submitOnChange: true, required: true)
	      input (name: "where", type: "string", title: "where?", submitOnChange: true, required: true)      
          input (name: "arrivedSwitch", type: "capability.switch", title: "Switch to turn on/off", submitOnChange: true, required: true, multiple: false)
    }
    section(getFormat("header-green", "LOGGING")){                       
			input(name: "logLevel",title: "IDE logging level",multiple: false,required: true,type: "enum",options: getLogLevels(),submitOnChange : false,defaultValue : "1")
    }
    section(getFormat("header-green", "APP NAME")){
        input (name: "thisName", type: "text", title: "App Name", submitOnChange: true)
        if(thisName) app.updateLabel("$thisName") else {if (who && where) app.updateSetting("thisName", "Location Notifier - $who is $where")}
    }
  }  
} 

def installed() {
  infolog "installed"
  initialize()
}

def updated() {
    infolog "updated"
    initialize()
    if ( arrivedSwitch.latestValue( "switch" ) == "on" ) {
        app.updateLabel("$thisName <span style=\"color:green;\">(TRUE)</span>")
    } else {
        app.updateLabel("$thisName <span style=\"color:#FF0000;\">(FALSE)</span>")
    }
}

def initialize() {
  infolog "initialize"
  unsubscribe()
  subscribeToEvents()
  state.prevLocation = null
}

def uninstalled() {
  unschedule()
  unsubscribe()
  infolog "uninstalled"
}

def subscribeToEvents() {
    if (who) {
    subscribe(who, "location", whoLocation)
    } else {
        log.warn "No sensor"
    }
}

def whoLocation(evt){
    debuglog "Location received: " + evt.value
    checkLocation(evt.value)
    // the place name can arrive a moment before the device's arrived/departed fields - look again shortly
    if (evt.value == where) runIn(10, "recheck")
}

def recheck() {
    checkLocation(who.currentValue("location"))
}

// not named evaluate(): that is Groovy's Script.evaluate, which the hub blocks (v1.1 failed on every event)
def checkLocation(loc) {
    // a device that reports transitions (OwnTracks) and says it has departed this place is not here,
    // whatever its location says; devices without those attributes behave as before
    boolean departedHere = (who.currentValue("transitionDirection") == "departed") && (who.currentValue("transitionRegion") == where)
    if (loc == where && departedHere) {
        infolog "Ignoring location '${loc}' - ${who} has departed ${where}"
        loc = "departed ${where}"
    }
    if (loc != state.prevLocation) {
        state.prevLocation = loc
        if (loc == where) {
            if ( arrivedSwitch.latestValue( "switch" ) != "on" ) {
                arrivedSwitch.on()
                infolog "${who} arrived at ${where}"
                app.updateLabel("$thisName <span style=\"color:green;\">(TRUE)</span>")
            } else {
                debuglog "MATCH - Location: " + loc
            }
        } else {
            if ( arrivedSwitch.latestValue( "switch" ) != "off" ) {
                arrivedSwitch.off()
                infolog "${who} left ${where}"
                app.updateLabel("$thisName <span style=\"color:#FF0000;\">(FALSE)</span>")
            } else {
                debuglog "NO MATCH - Location: " + loc
            }
        }
    }
}




def getFormat(type, myText=""){			// Modified from @Stephack Code   
	if(type == "header-green") return "<div style='color:#ffffff;font-weight: bold;background-color:#81BC00;border: 1px solid;box-shadow: 2px 3px #A9A9A9'>${myText}</div>"
    if(type == "line") return "<hr style='background-color:#1A77C9; height: 1px; border: 0;'>"
    if(type == "title") return "<h2 style='color:#1A77C9;font-weight: bold'>${myText}</h2>"
    if(type == "title2") return "<div style='color:#1A77C9;font-weight: bold'>${myText}</div>"
}

def debuglog(statement)
{   
	def logL = 0
    if (logLevel) logL = logLevel.toInteger()
    if (logL == 0) {return}//bail
    else if (logL >= 2)
	{
		log.debug("$thisName: " + statement)
	}
}
def infolog(statement)
{       
	def logL = 0
    if (logLevel) logL = logLevel.toInteger()
    if (logL == 0) {return}//bail
    else if (logL >= 1)
	{
		log.info("$thisName: " + statement)
	}
}
def getLogLevels(){
    return [["0":"None"],["1":"Running"],["2":"NeedHelp"]]
}

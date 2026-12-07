extends AudioStreamPlayer
var sounds : Dictionary ={
	"Blip" : preload("res://assets/audio/blip.wav"),
	"Send" : preload("res://assets/audio/send.wav"),
	"Step" : preload("res://assets/audio/footstep.wav")
}
var audio = "Blip"


# Called when the node enters the scene tree for the first time.
func _ready() -> void:
	self.stream = sounds[audio]
	if audio != "Send":
		self.pitch_scale = 1 + randf_range(-0.5,0.5)
	self.play()
	await self.finished
	self.queue_free()


# Called every frame. 'delta' is the elapsed time since the previous frame.
func _process(delta: float) -> void:
	pass
